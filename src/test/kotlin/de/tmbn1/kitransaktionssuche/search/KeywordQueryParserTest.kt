package de.tmbn1.kitransaktionssuche.search

import kotlin.test.Test
import kotlin.test.assertEquals

class KeywordQueryParserTest {

    private val parser = KeywordQueryParser()

    @Test
    fun `leere Eingabe ergibt leeren Filter`() {
        assertEquals(SearchFilter(), parser.parse(""))
        assertEquals(SearchFilter(), parser.parse("   "))
    }

    @Test
    fun `ein Wort wird kleingeschrieben zum Stichwort`() {
        assertEquals(SearchFilter(keywords = listOf("frischmarkt")), parser.parse("Frischmarkt"))
    }

    @Test
    fun `Fuellwoerter und Satzzeichen werden entfernt`() {
        val filter = parser.parse("Wie viel habe ich für Lebensmittel ausgegeben?")
        assertEquals(listOf("lebensmittel"), filter.keywords)
    }

    @Test
    fun `mehrere Stichwoerter bleiben in ihrer Reihenfolge`() {
        assertEquals(listOf("trattoria", "sonnenhof"), parser.parse("Trattoria, Sonnenhof!").keywords)
    }

    @Test
    fun `doppelte Stichwoerter kommen nur einmal vor`() {
        assertEquals(listOf("stadtwerke"), parser.parse("Stadtwerke stadtwerke STADTWERKE").keywords)
    }

    @Test
    fun `Umlaute und Ziffern bleiben erhalten`() {
        assertEquals(listOf("mobilität", "2026"), parser.parse("Mobilität 2026").keywords)
    }

    @Test
    fun `nur Fuellwoerter ergeben leeren Filter`() {
        assertEquals(SearchFilter(), parser.parse("Was habe ich?"))
    }

    @Test
    fun `Stichwortsuche setzt keine anderen Filterfelder`() {
        val filter = parser.parse("Miete Oktober")
        assertEquals(SearchFilter(keywords = listOf("miete", "oktober")), filter)
    }
}
