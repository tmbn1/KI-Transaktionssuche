package de.tmbn1.kitransaktionssuche.search

import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlin.test.Test
import kotlin.test.assertEquals

class GermanMonthsTest {

    @Test
    fun `Monat ohne Jahr ist sein letztes Vorkommen bis heute`() {
        val march = LocalDate(2026, 3, 10)

        assertEquals(Pair(LocalDate(2025, 12, 1), LocalDate(2025, 12, 31)), lastOccurrence(Month.DECEMBER, march))
        assertEquals(Pair(LocalDate(2026, 2, 1), LocalDate(2026, 2, 28)), lastOccurrence(Month.FEBRUARY, march))
        assertEquals(Pair(LocalDate(2026, 3, 1), LocalDate(2026, 3, 31)), lastOccurrence(Month.MARCH, march))
        assertEquals(Pair(LocalDate(2024, 2, 1), LocalDate(2024, 2, 29)), lastOccurrence(Month.FEBRUARY, LocalDate(2024, 3, 1)))
    }

    @Test
    fun `Monatsnamen kleingeschrieben, Maerz auch ohne Umlaut`() {
        assertEquals(13, GERMAN_MONTHS.size)
        assertEquals(Month.JANUARY, GERMAN_MONTHS["januar"])
        assertEquals(Month.MARCH, GERMAN_MONTHS["märz"])
        assertEquals(Month.MARCH, GERMAN_MONTHS["maerz"])
        assertEquals(Month.DECEMBER, GERMAN_MONTHS["dezember"])
    }
}
