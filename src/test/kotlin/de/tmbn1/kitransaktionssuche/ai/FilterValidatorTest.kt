package de.tmbn1.kitransaktionssuche.ai

import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.search.Aggregation
import de.tmbn1.kitransaktionssuche.search.Direction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FilterValidatorTest {

    private val today = LocalDate(2026, 11, 25)

    @Test
    fun `gueltiger Filter wird vollstaendig uebernommen`() {
        val raw = ModelFilter(
            categories = listOf("LEBENSMITTEL", "RESTAURANT"),
            counterparty = "Frischmarkt",
            dateFrom = "2026-10-01",
            dateTo = "2026-10-31",
            minAmountEuro = 10.5,
            maxAmountEuro = 100.0,
            direction = "EXPENSE",
            aggregation = "SUM",
        )

        val parsed = validateFilter(raw, today)

        val expected = SearchFilter(
            categories = setOf(Category.LEBENSMITTEL, Category.RESTAURANT),
            counterparty = "Frischmarkt",
            dateFrom = LocalDate(2026, 10, 1),
            dateTo = LocalDate(2026, 10, 31),
            minAmountCents = 1_050,
            maxAmountCents = 10_000,
            direction = Direction.EXPENSE,
            aggregation = Aggregation.SUM,
        )
        assertEquals(expected, parsed.filter)
        assertEquals(emptyList(), parsed.notices)
    }

    @Test
    fun `leerer Modellfilter ergibt leeren Filter ohne Hinweise`() {
        assertEquals(ParsedQuery(SearchFilter()), validateFilter(ModelFilter(), today))
    }

    // Regel 2: ungültiges Datum oder dateFrom nach dateTo

    @Test
    fun `ungueltiges Datum verwirft den Zeitraum mit Hinweis, Rest bleibt`() {
        for (invalid in listOf("2026-13-01", "2026-02-30", "gestern", "01.10.2026")) {
            val raw = ModelFilter(categories = listOf("MIETE"), dateFrom = invalid, dateTo = "2026-10-31")

            val parsed = validateFilter(raw, today)

            assertNull(parsed.filter.dateFrom, invalid)
            assertNull(parsed.filter.dateTo, invalid)
            assertEquals(setOf(Category.MIETE), parsed.filter.categories)
            assertEquals(1, parsed.notices.size)
        }
    }

    @Test
    fun `dateFrom nach dateTo verwirft den Zeitraum mit Hinweis`() {
        val parsed = validateFilter(ModelFilter(dateFrom = "2026-10-31", dateTo = "2026-10-01"), today)

        assertNull(parsed.filter.dateFrom)
        assertNull(parsed.filter.dateTo)
        assertEquals(1, parsed.notices.size)
    }

    @Test
    fun `gleiches Datum als Anfang und Ende ist erlaubt`() {
        val parsed = validateFilter(ModelFilter(dateFrom = "2026-10-12", dateTo = "2026-10-12"), today)

        assertEquals(LocalDate(2026, 10, 12), parsed.filter.dateFrom)
        assertEquals(LocalDate(2026, 10, 12), parsed.filter.dateTo)
        assertEquals(emptyList(), parsed.notices)
    }

    @Test
    fun `eine einzelne Datumsgrenze bleibt erhalten`() {
        assertEquals(LocalDate(2026, 7, 1), validateFilter(ModelFilter(dateFrom = "2026-07-01"), today).filter.dateFrom)
        assertEquals(LocalDate(2026, 7, 31), validateFilter(ModelFilter(dateTo = "2026-07-31"), today).filter.dateTo)
    }

    @Test
    fun `leere Datumsstrings gelten als nicht gesetzt`() {
        val parsed = validateFilter(ModelFilter(dateFrom = "", dateTo = "  "), today)

        assertNull(parsed.filter.dateFrom)
        assertNull(parsed.filter.dateTo)
        assertEquals(emptyList(), parsed.notices)
    }

    // Regel 3: Zeitraum in der Zukunft

    @Test
    fun `Ende in der Zukunft wird auf heute begrenzt`() {
        val parsed = validateFilter(ModelFilter(dateFrom = "2026-11-01", dateTo = "2026-11-30"), today)

        assertEquals(LocalDate(2026, 11, 1), parsed.filter.dateFrom)
        assertEquals(today, parsed.filter.dateTo)
        assertEquals(emptyList(), parsed.notices)
    }

    @Test
    fun `Zeitraum komplett in der Zukunft wird mit Hinweis verworfen`() {
        val parsed = validateFilter(ModelFilter(dateFrom = "2026-12-01", dateTo = "2026-12-31"), today)

        assertNull(parsed.filter.dateFrom)
        assertNull(parsed.filter.dateTo)
        assertEquals(1, parsed.notices.size)
    }

    @Test
    fun `Zeitraum, der heute beginnt, ist erlaubt`() {
        val parsed = validateFilter(ModelFilter(dateFrom = "2026-11-25"), today)

        assertEquals(today, parsed.filter.dateFrom)
        assertEquals(emptyList(), parsed.notices)
    }

    // Regel 4: Beträge

    @Test
    fun `negativer Betrag verwirft den Betragsfilter mit Hinweis`() {
        val parsed = validateFilter(ModelFilter(minAmountEuro = -50.0, maxAmountEuro = 100.0), today)

        assertNull(parsed.filter.minAmountCents)
        assertNull(parsed.filter.maxAmountCents)
        assertEquals(1, parsed.notices.size)
    }

    @Test
    fun `unplausibel hoher Betrag verwirft den Betragsfilter`() {
        val parsed = validateFilter(ModelFilter(maxAmountEuro = MAX_AMOUNT_EURO + 0.01), today)

        assertNull(parsed.filter.maxAmountCents)
        assertEquals(1, parsed.notices.size)
    }

    @Test
    fun `Hoechstgrenze fuer Betraege ist noch erlaubt`() {
        val parsed = validateFilter(ModelFilter(minAmountEuro = 0.0, maxAmountEuro = MAX_AMOUNT_EURO), today)

        assertEquals(0, parsed.filter.minAmountCents)
        assertEquals(100_000_000, parsed.filter.maxAmountCents)
        assertEquals(emptyList(), parsed.notices)
    }

    @Test
    fun `Minimum ueber Maximum verwirft den Betragsfilter`() {
        val parsed = validateFilter(ModelFilter(minAmountEuro = 200.0, maxAmountEuro = 100.0), today)

        assertNull(parsed.filter.minAmountCents)
        assertNull(parsed.filter.maxAmountCents)
        assertEquals(1, parsed.notices.size)
    }

    @Test
    fun `ungueltiger Betrag laesst den Zeitraum unberuehrt`() {
        val parsed = validateFilter(ModelFilter(dateFrom = "2026-10-01", minAmountEuro = -1.0), today)

        assertEquals(LocalDate(2026, 10, 1), parsed.filter.dateFrom)
        assertNull(parsed.filter.minAmountCents)
    }

    // Regel 7: Euro erst nach der Prüfung in Cent

    @Test
    fun `Euro werden kaufmaennisch gerundet in Cent umgerechnet`() {
        assertEquals(10, euroToCents(0.1))
        assertEquals(1_999, euroToCents(19.99))
        assertEquals(1_235, euroToCents(12.345))
        assertEquals(1_234, euroToCents(12.344))
        assertEquals(5_000, euroToCents(50.0))
    }

    // Regel 5: Empfänger

    @Test
    fun `Empfaenger wird getrimmt und auf 50 Zeichen gekuerzt`() {
        assertEquals("Stadtwerke", validateFilter(ModelFilter(counterparty = "  Stadtwerke  "), today).filter.counterparty)

        val long = "A".repeat(80)
        assertEquals("A".repeat(MAX_COUNTERPARTY_LENGTH), validateFilter(ModelFilter(counterparty = long), today).filter.counterparty)
    }

    @Test
    fun `leerer Empfaenger gilt als nicht gesetzt`() {
        assertNull(validateFilter(ModelFilter(counterparty = "   "), today).filter.counterparty)
    }

    // Aufzählungen

    @Test
    fun `unbekannte Kategorien werden ignoriert, Schreibweise ist egal`() {
        val parsed = validateFilter(ModelFilter(categories = listOf("lebensmittel", "TRAUMURLAUB", " ABOS ")), today)

        assertEquals(setOf(Category.LEBENSMITTEL, Category.ABOS), parsed.filter.categories)
    }

    @Test
    fun `unbekannte Richtung und Auswertung fallen auf Standardwerte zurueck`() {
        val parsed = validateFilter(ModelFilter(direction = "RAUS", aggregation = "AVERAGE"), today)

        assertEquals(Direction.ANY, parsed.filter.direction)
        assertEquals(Aggregation.LIST, parsed.filter.aggregation)
    }

    @Test
    fun `mehrere Fehler erzeugen mehrere Hinweise`() {
        val parsed = validateFilter(ModelFilter(dateFrom = "kaputt", minAmountEuro = -5.0), today)

        assertEquals(2, parsed.notices.size)
        assertTrue(parsed.notices.all { it.isNotBlank() })
    }
}
