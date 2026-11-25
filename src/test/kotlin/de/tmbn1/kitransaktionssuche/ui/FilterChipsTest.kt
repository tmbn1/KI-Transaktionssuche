package de.tmbn1.kitransaktionssuche.ui

import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.search.Aggregation
import de.tmbn1.kitransaktionssuche.search.Direction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FilterChipsTest {

    /** Geschütztes Leerzeichen vor dem €, wie in [formatEuro]. */
    private val nbsp = ' '

    private val fullFilter = SearchFilter(
        categories = setOf(Category.RESTAURANT, Category.LEBENSMITTEL),
        counterparty = "Frischmarkt",
        dateFrom = LocalDate(2026, 10, 1),
        dateTo = LocalDate(2026, 10, 31),
        minAmountCents = 5_000,
        maxAmountCents = 10_000,
        direction = Direction.EXPENSE,
        aggregation = Aggregation.SUM,
        keywords = listOf("nord"),
    )

    @Test
    fun `leerer Filter ergibt keine Chips`() {
        assertEquals(emptyList(), filterChips(SearchFilter()))
        // Die Auswertungsart allein ist kein Chip.
        assertEquals(emptyList(), filterChips(SearchFilter(aggregation = Aggregation.COUNT)))
    }

    @Test
    fun `jedes Kriterium wird ein Chip, Kategorien in Enum-Reihenfolge`() {
        val labels = filterChips(fullFilter).map { it.label }

        assertEquals(
            listOf(
                "Lebensmittel",
                "Restaurant",
                "Empfänger: Frischmarkt",
                "01.10.–31.10.2026",
                "50,00$nbsp€ bis 100,00$nbsp€",
                "Nur Ausgaben",
                "„nord“",
            ),
            labels,
        )
    }

    @Test
    fun `Entfernen eines Chips entfernt nur sein Kriterium`() {
        val chips = filterChips(fullFilter).associateBy { it.label }

        assertEquals(fullFilter.copy(categories = setOf(Category.RESTAURANT)), chips.getValue("Lebensmittel").remove(fullFilter))
        assertEquals(fullFilter.copy(counterparty = null), chips.getValue("Empfänger: Frischmarkt").remove(fullFilter))
        assertEquals(fullFilter.copy(dateFrom = null, dateTo = null), chips.getValue("01.10.–31.10.2026").remove(fullFilter))
        assertEquals(
            fullFilter.copy(minAmountCents = null, maxAmountCents = null),
            chips.getValue("50,00$nbsp€ bis 100,00$nbsp€").remove(fullFilter),
        )
        assertEquals(fullFilter.copy(direction = Direction.ANY), chips.getValue("Nur Ausgaben").remove(fullFilter))
        assertEquals(fullFilter.copy(keywords = emptyList()), chips.getValue("„nord“").remove(fullFilter))
    }

    @Test
    fun `alle Chips entfernen ergibt bis auf die Auswertungsart einen leeren Filter`() {
        val emptied = filterChips(fullFilter).fold(fullFilter) { filter, chip -> chip.remove(filter) }

        assertEquals(SearchFilter(aggregation = Aggregation.SUM), emptied)
    }

    @Test
    fun `Eingaenge werden als Chip angezeigt`() {
        assertEquals(listOf("Nur Eingänge"), filterChips(SearchFilter(direction = Direction.INCOME)).map { it.label })
    }

    @Test
    fun `Datumsbeschriftungen`() {
        val oct1 = LocalDate(2026, 10, 1)
        assertNull(dateRangeLabel(null, null))
        assertEquals("ab 01.10.2026", dateRangeLabel(oct1, null))
        assertEquals("bis 01.10.2026", dateRangeLabel(null, oct1))
        assertEquals("01.10.2026", dateRangeLabel(oct1, oct1))
        assertEquals("15.12.2025–15.01.2026", dateRangeLabel(LocalDate(2025, 12, 15), LocalDate(2026, 1, 15)))
    }

    @Test
    fun `Betragsbeschriftungen`() {
        assertNull(amountRangeLabel(null, null))
        assertEquals("ab 100,00$nbsp€", amountRangeLabel(10_000, null))
        assertEquals("bis 20,50$nbsp€", amountRangeLabel(null, 2_050))
    }
}
