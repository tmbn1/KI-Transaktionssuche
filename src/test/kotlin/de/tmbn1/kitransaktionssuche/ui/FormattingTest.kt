package de.tmbn1.kitransaktionssuche.ui

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class FormattingTest {

    /** Geschütztes Leerzeichen, das Java zwischen Zahl und € setzt. */
    private val nbsp = '\u00A0'

    @Test
    fun `negativer Betrag mit Tausenderpunkt und Komma`() {
        assertEquals("-1.234,56$nbsp€", (-123_456L).formatEuro())
    }

    @Test
    fun `positiver Betrag ohne Vorzeichen`() {
        assertEquals("2.850,00$nbsp€", 285_000L.formatEuro())
    }

    @Test
    fun `null Euro`() {
        assertEquals("0,00$nbsp€", 0L.formatEuro())
    }

    @Test
    fun `Centbetraege unter einem Euro`() {
        assertEquals("0,05$nbsp€", 5L.formatEuro())
        assertEquals("-0,99$nbsp€", (-99L).formatEuro())
    }

    @Test
    fun `vor dem Euro-Zeichen steht ein geschuetztes und kein normales Leerzeichen`() {
        val text = 100L.formatEuro()
        assertEquals(nbsp, text[text.length - 2])
    }

    @Test
    fun `sehr grosse Betraege ohne Rundungsfehler`() {
        // Long.MAX_VALUE lässt sich als Double nicht exakt darstellen; über BigDecimal stimmt jede Stelle.
        assertEquals("92.233.720.368.547.758,07$nbsp€", Long.MAX_VALUE.formatEuro())
    }

    @Test
    fun `Datum im deutschen Format mit fuehrenden Nullen`() {
        assertEquals("05.03.2026", LocalDate(2026, 3, 5).formatGerman())
        assertEquals("31.12.2025", LocalDate(2025, 12, 31).formatGerman())
    }
}
