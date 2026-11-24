package de.tmbn1.kitransaktionssuche.search

import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.domain.Transaction
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TransactionSearchTest {

    // Kleine, handgeschriebene Liste, damit sich jede erwartete Summe von Hand nachrechnen lässt.
    //  id  Datum       Betrag (Cent)  Empfänger                  Kategorie
    //   1  01.10.2026     +285.000    Musterfirma Beispiel GmbH  GEHALT
    //   2  03.10.2026      -95.000    Wohnbau Musterstadt eG     MIETE
    //   3  05.10.2026       -2.340    Frischmarkt Nord           LEBENSMITTEL
    //   4  12.10.2026       -4.250    Trattoria Sonnenhof        RESTAURANT
    //   5  31.10.2026      -10.000    Technikwelt Elektro        SHOPPING
    //   6  01.11.2026       -8.400    Stadtwerke Musterstadt     SONSTIGES
    //   7  02.11.2026       -6.150    Frischmarkt Nord           LEBENSMITTEL
    private val transactions = listOf(
        tx(1, LocalDate(2026, 10, 1), 285_000, "Musterfirma Beispiel GmbH", "Gehalt Oktober 2026", Category.GEHALT),
        tx(2, LocalDate(2026, 10, 3), -95_000, "Wohnbau Musterstadt eG", "Miete Oktober 2026", Category.MIETE),
        tx(3, LocalDate(2026, 10, 5), -2_340, "Frischmarkt Nord", "Kartenzahlung", Category.LEBENSMITTEL),
        tx(4, LocalDate(2026, 10, 12), -4_250, "Trattoria Sonnenhof", "Kartenzahlung", Category.RESTAURANT),
        tx(5, LocalDate(2026, 10, 31), -10_000, "Technikwelt Elektro", "Lastschrift Bestellung", Category.SHOPPING),
        tx(6, LocalDate(2026, 11, 1), -8_400, "Stadtwerke Musterstadt", "Abschlag Strom November 2026", Category.SONSTIGES),
        tx(7, LocalDate(2026, 11, 2), -6_150, "Frischmarkt Nord", "Kartenzahlung", Category.LEBENSMITTEL),
    )

    private val october1 = LocalDate(2026, 10, 1)
    private val october31 = LocalDate(2026, 10, 31)

    // --- leerer Filter ---

    @Test
    fun `leerer Filter liefert alle Umsaetze mit Summe und Anzahl`() {
        val result = applyFilter(SearchFilter(), transactions)

        assertEquals(transactions, result.transactions)
        assertEquals(7, result.count)
        assertEquals(158_860, result.totalCents) // 285.000 - 126.140
    }

    @Test
    fun `Reihenfolge der Eingabeliste bleibt erhalten`() {
        val reversed = transactions.reversed()
        val result = applyFilter(SearchFilter(direction = Direction.EXPENSE), reversed)
        assertEquals(listOf(7, 6, 5, 4, 3, 2), ids(result))
    }

    // --- Zeitraum ---

    @Test
    fun `Zeitraum schliesst beide Grenzen ein`() {
        val result = applyFilter(SearchFilter(dateFrom = october1, dateTo = october31), transactions)

        assertEquals(listOf(1, 2, 3, 4, 5), ids(result))
        assertEquals(173_410, result.totalCents) // 285.000 - 95.000 - 2.340 - 4.250 - 10.000
    }

    @Test
    fun `nur dateFrom gesetzt`() {
        val result = applyFilter(SearchFilter(dateFrom = LocalDate(2026, 11, 1)), transactions)

        assertEquals(listOf(6, 7), ids(result))
        assertEquals(-14_550, result.totalCents)
    }

    @Test
    fun `nur dateTo gesetzt`() {
        val result = applyFilter(SearchFilter(dateTo = LocalDate(2026, 10, 3)), transactions)
        assertEquals(listOf(1, 2), ids(result))
    }

    @Test
    fun `Zeitraum ueber genau einen Tag`() {
        val day = LocalDate(2026, 10, 12)
        val result = applyFilter(SearchFilter(dateFrom = day, dateTo = day), transactions)
        assertEquals(listOf(4), ids(result))
    }

    // --- Kategorie ---

    @Test
    fun `eine Kategorie`() {
        val result = applyFilter(SearchFilter(categories = setOf(Category.LEBENSMITTEL)), transactions)

        assertEquals(listOf(3, 7), ids(result))
        assertEquals(-8_490, result.totalCents)
    }

    @Test
    fun `mehrere Kategorien sind ODER-verknuepft`() {
        val filter = SearchFilter(categories = setOf(Category.RESTAURANT, Category.SHOPPING))
        val result = applyFilter(filter, transactions)

        assertEquals(listOf(4, 5), ids(result))
        assertEquals(-14_250, result.totalCents)
    }

    // --- Betragsgrenzen (ohne Vorzeichen, inklusive) ---

    @Test
    fun `Mindestbetrag vergleicht ohne Vorzeichen und schliesst die Grenze ein`() {
        val result = applyFilter(SearchFilter(minAmountCents = 10_000), transactions)
        // 285.000 (Gehalt), 95.000 (Miete) und genau 10.000 (Technikwelt)
        assertEquals(listOf(1, 2, 5), ids(result))
    }

    @Test
    fun `Hoechstbetrag vergleicht ohne Vorzeichen und schliesst die Grenze ein`() {
        val result = applyFilter(SearchFilter(maxAmountCents = 4_250), transactions)
        assertEquals(listOf(3, 4), ids(result))
    }

    @Test
    fun `Betragsspanne mit Minimum und Maximum`() {
        val result = applyFilter(SearchFilter(minAmountCents = 4_250, maxAmountCents = 10_000), transactions)
        assertEquals(listOf(4, 5, 6, 7), ids(result))
    }

    // --- Richtung ---

    @Test
    fun `nur Ausgaben`() {
        val result = applyFilter(SearchFilter(direction = Direction.EXPENSE), transactions)

        assertEquals(listOf(2, 3, 4, 5, 6, 7), ids(result))
        assertEquals(-126_140, result.totalCents)
    }

    @Test
    fun `nur Eingaenge`() {
        val result = applyFilter(SearchFilter(direction = Direction.INCOME), transactions)

        assertEquals(listOf(1), ids(result))
        assertEquals(285_000, result.totalCents)
    }

    // --- Empfänger ---

    @Test
    fun `Empfaenger als Teilstring ohne Ruecksicht auf Gross- und Kleinschreibung`() {
        assertEquals(listOf(3, 7), ids(applyFilter(SearchFilter(counterparty = "frischmarkt"), transactions)))
        assertEquals(listOf(2, 6), ids(applyFilter(SearchFilter(counterparty = "MUSTERSTADT"), transactions)))
    }

    // --- Stichwörter ---

    @Test
    fun `Stichwort im Empfaenger`() {
        val result = applyFilter(SearchFilter(keywords = listOf("trattoria")), transactions)
        assertEquals(listOf(4), ids(result))
    }

    @Test
    fun `Stichwort im Verwendungszweck`() {
        val result = applyFilter(SearchFilter(keywords = listOf("strom")), transactions)
        assertEquals(listOf(6), ids(result))
    }

    @Test
    fun `Stichwort im Kategorienamen`() {
        // "lebensmittel" steht weder im Empfänger noch im Verwendungszweck, nur im Label der Kategorie.
        val result = applyFilter(SearchFilter(keywords = listOf("lebensmittel")), transactions)
        assertEquals(listOf(3, 7), ids(result))
    }

    @Test
    fun `mehrere Stichwoerter muessen alle vorkommen`() {
        // "kartenzahlung" passt auf 3, 4 und 7; zusammen mit "trattoria" bleibt nur 4.
        val result = applyFilter(SearchFilter(keywords = listOf("kartenzahlung", "trattoria")), transactions)
        assertEquals(listOf(4), ids(result))
    }

    @Test
    fun `Stichwoerter duerfen in verschiedenen Feldern stehen`() {
        // "frischmarkt" im Empfänger, "lebensmittel" in der Kategorie
        val result = applyFilter(SearchFilter(keywords = listOf("frischmarkt", "lebensmittel")), transactions)
        assertEquals(listOf(3, 7), ids(result))
    }

    // --- Kombinationen ---

    @Test
    fun `Kategorie und Zeitraum`() {
        val filter = SearchFilter(
            categories = setOf(Category.LEBENSMITTEL),
            dateFrom = october1,
            dateTo = october31,
        )
        val result = applyFilter(filter, transactions)

        assertEquals(listOf(3), ids(result))
        assertEquals(-2_340, result.totalCents)
    }

    @Test
    fun `Ausgaben im Oktober ab 50 Euro`() {
        val filter = SearchFilter(
            dateFrom = october1,
            dateTo = october31,
            minAmountCents = 5_000,
            direction = Direction.EXPENSE,
        )
        val result = applyFilter(filter, transactions)

        // Das Gehalt (Eingang) und kleine Beträge fallen heraus.
        assertEquals(listOf(2, 5), ids(result))
        assertEquals(-105_000, result.totalCents)
    }

    @Test
    fun `Empfaenger, Kategorie und Hoechstbetrag zusammen`() {
        val filter = SearchFilter(
            counterparty = "Frischmarkt",
            categories = setOf(Category.LEBENSMITTEL),
            maxAmountCents = 5_000,
        )
        assertEquals(listOf(3), ids(applyFilter(filter, transactions)))
    }

    @Test
    fun `Aggregation aendert die Treffer nicht`() {
        val base = SearchFilter(categories = setOf(Category.LEBENSMITTEL))
        val list = applyFilter(base, transactions)
        for (aggregation in Aggregation.entries) {
            assertEquals(list, applyFilter(base.copy(aggregation = aggregation), transactions))
        }
    }

    // --- leeres Ergebnis ---

    @Test
    fun `leeres Ergebnis hat Summe 0 und Anzahl 0`() {
        val result = applyFilter(SearchFilter(categories = setOf(Category.VERSICHERUNG)), transactions)

        assertTrue(result.transactions.isEmpty())
        assertEquals(0, result.count)
        assertEquals(0, result.totalCents)
    }

    @Test
    fun `sich widersprechende Kriterien liefern nichts`() {
        val filter = SearchFilter(categories = setOf(Category.GEHALT), direction = Direction.EXPENSE)
        assertEquals(0, applyFilter(filter, transactions).count)
    }

    @Test
    fun `leere Umsatzliste liefert leeres Ergebnis`() {
        val result = applyFilter(SearchFilter(), emptyList())
        assertEquals(SearchResult(emptyList(), 0), result)
    }

    private fun ids(result: SearchResult): List<Int> = result.transactions.map { it.id }

    private fun tx(
        id: Int,
        date: LocalDate,
        amountCents: Long,
        counterparty: String,
        purpose: String,
        category: Category,
    ) = Transaction(id, date, amountCents, counterparty, purpose, category)
}
