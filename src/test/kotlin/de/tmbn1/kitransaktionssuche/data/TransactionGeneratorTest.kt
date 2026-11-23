package de.tmbn1.kitransaktionssuche.data

import de.tmbn1.kitransaktionssuche.domain.Category
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class TransactionGeneratorTest {

    // Festes "heute", damit die Tests unabhängig vom echten Datum sind.
    private val endDate = LocalDate(2026, 11, 23)
    private val transactions = TransactionGenerator().generate(endDate)

    @Test
    fun `gleicher Seed ergibt dieselbe Liste`() {
        val again = TransactionGenerator(seed = 42).generate(endDate)
        assertEquals(transactions, again)
    }

    @Test
    fun `anderer Seed ergibt eine andere Liste`() {
        val other = TransactionGenerator(seed = 7).generate(endDate)
        assertNotEquals(transactions, other)
    }

    @Test
    fun `jeder der 12 Monate enthaelt genau ein Gehalt`() {
        val salariesPerMonth = transactions
            .filter { it.category == Category.GEHALT }
            .groupingBy { it.date.yearMonth }
            .eachCount()

        assertEquals(12, salariesPerMonth.size)
        assertTrue(salariesPerMonth.values.all { it == 1 }, "Gehälter je Monat: $salariesPerMonth")
    }

    @Test
    fun `alle Umsaetze liegen im Zeitraum und keiner in der Zukunft`() {
        val startDate = LocalDate(2025, 12, 1)
        assertEquals(startDate, transactions.minOf { it.date })
        assertTrue(transactions.all { it.date in startDate..endDate })
    }

    @Test
    fun `Liste ist nach Datum sortiert und IDs laufen ab 1`() {
        assertEquals(transactions.sortedBy { it.date }, transactions)
        assertEquals((1..transactions.size).toList(), transactions.map { it.id })
    }

    @Test
    fun `Gehalt ist positiv, alle anderen Umsaetze sind negativ`() {
        for (transaction in transactions) {
            if (transaction.category == Category.GEHALT) {
                assertTrue(transaction.amountCents > 0, "Gehalt muss positiv sein: $transaction")
            } else {
                assertTrue(transaction.amountCents < 0, "Ausgabe muss negativ sein: $transaction")
            }
        }
    }

    @Test
    fun `jede volle Woche enthaelt zwei bis drei Lebensmitteleinkaeufe`() {
        val groceries = transactions.filter { it.category == Category.LEBENSMITTEL }
        val startDate = transactions.first().date

        // Erster Montag im Zeitraum; geprüft werden nur Wochen, die komplett im Zeitraum liegen.
        var monday = startDate
        while (monday.dayOfWeek != DayOfWeek.MONDAY) monday = monday.plus(1, DateTimeUnit.DAY)

        var checkedWeeks = 0
        while (monday.plus(6, DateTimeUnit.DAY) <= endDate) {
            val sunday = monday.plus(6, DateTimeUnit.DAY)
            val count = groceries.count { it.date in monday..sunday }
            assertTrue(count in 2..3, "Woche ab $monday hat $count Einkäufe")
            checkedWeeks++
            monday = monday.plus(1, DateTimeUnit.WEEK)
        }
        assertTrue(checkedWeeks >= 50, "Nur $checkedWeeks Wochen geprüft")
    }

    @Test
    fun `Zeitraum folgt dem uebergebenen Datum`() {
        val laterEnd = endDate.plus(1, DateTimeUnit.YEAR)
        val later = TransactionGenerator().generate(laterEnd)
        assertEquals(laterEnd.minus(11, DateTimeUnit.MONTH).yearMonth.firstDay, later.first().date)
        assertTrue(later.all { it.date <= laterEnd })
    }
}
