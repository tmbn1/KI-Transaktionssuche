package de.tmbn1.kitransaktionssuche.ui

import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.domain.Transaction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchStateHolderTest {

    private val transactions = listOf(
        Transaction(1, LocalDate(2026, 10, 1), 285_000, "Musterfirma Beispiel GmbH", "Gehalt Oktober 2026", Category.GEHALT),
        Transaction(2, LocalDate(2026, 10, 5), -2_340, "Frischmarkt Nord", "Kartenzahlung", Category.LEBENSMITTEL),
        Transaction(3, LocalDate(2026, 10, 12), -4_250, "Trattoria Sonnenhof", "Kartenzahlung", Category.RESTAURANT),
        Transaction(4, LocalDate(2026, 11, 2), -6_150, "Frischmarkt Nord", "Kartenzahlung", Category.LEBENSMITTEL),
    )

    @Test
    fun `am Anfang sind alle Umsaetze sichtbar, neueste zuerst`() {
        val state = SearchStateHolder(transactions).state.value

        assertEquals("", state.query)
        assertEquals(SearchFilter(), state.filter)
        assertEquals(listOf(4, 3, 2, 1), state.result.transactions.map { it.id })
        assertEquals(272_260, state.result.totalCents)
    }

    @Test
    fun `Tippen aendert nur den Suchtext, nicht das Ergebnis`() {
        val holder = SearchStateHolder(transactions)
        holder.onQueryChange("Frischmarkt")

        val state = holder.state.value
        assertEquals("Frischmarkt", state.query)
        assertEquals(4, state.result.count)
    }

    @Test
    fun `Suche filtert die Liste und berechnet die Summe`() {
        val holder = SearchStateHolder(transactions)
        holder.onQueryChange("Wie viel bei Frischmarkt?")
        holder.search()

        val state = holder.state.value
        assertEquals(listOf("frischmarkt"), state.filter.keywords)
        assertEquals(listOf(4, 2), state.result.transactions.map { it.id })
        assertEquals(-8_490, state.result.totalCents)
    }

    @Test
    fun `leere Suche zeigt wieder alle Umsaetze`() {
        val holder = SearchStateHolder(transactions)
        holder.onQueryChange("Trattoria")
        holder.search()
        holder.onQueryChange("")
        holder.search()

        assertEquals(4, holder.state.value.result.count)
    }
}
