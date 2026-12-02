package de.tmbn1.kitransaktionssuche.ui

import de.tmbn1.kitransaktionssuche.ai.FakeQueryParser
import de.tmbn1.kitransaktionssuche.ai.FilterSource
import de.tmbn1.kitransaktionssuche.ai.ParsedQuery
import de.tmbn1.kitransaktionssuche.ai.QueryParseException
import de.tmbn1.kitransaktionssuche.ai.SmartSearch
import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.domain.Transaction
import de.tmbn1.kitransaktionssuche.search.Direction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

// advanceUntilIdle, advanceTimeBy und currentTime sind in kotlinx-coroutines-test noch als experimentell markiert.
@OptIn(ExperimentalCoroutinesApi::class)
class SearchStateHolderTest {

    private val transactions = listOf(
        Transaction(1, LocalDate(2026, 10, 1), 285_000, "Musterfirma Beispiel GmbH", "Gehalt Oktober 2026", Category.GEHALT),
        Transaction(2, LocalDate(2026, 10, 5), -2_340, "Frischmarkt Nord", "Kartenzahlung", Category.LEBENSMITTEL),
        Transaction(3, LocalDate(2026, 10, 12), -4_250, "Trattoria Sonnenhof", "Kartenzahlung", Category.RESTAURANT),
        Transaction(4, LocalDate(2026, 11, 2), -6_150, "Frischmarkt Nord", "Kartenzahlung", Category.LEBENSMITTEL),
    )

    private val foodExpenses = SearchFilter(categories = setOf(Category.LEBENSMITTEL), direction = Direction.EXPENSE)

    /** Die Suchen laufen in der TestScope von `runTest`, also mit virtueller Zeit. */
    private fun TestScope.holder(parser: FakeQueryParser) = SearchStateHolder(
        transactions = transactions,
        smartSearch = SmartSearch(parser, onAiFailure = {}),
        scope = this,
        today = { LocalDate(2026, 11, 25) },
    )

    @Test
    fun `am Anfang sind alle Umsaetze sichtbar, neueste zuerst`() = runTest {
        val state = holder(FakeQueryParser { error("unbenutzt") }).state.value

        assertEquals("", state.query)
        assertEquals(SearchFilter(), state.filter)
        assertEquals(listOf(4, 3, 2, 1), state.result.transactions.map { it.id })
        assertEquals(272_260, state.result.totalCents)
        assertFalse(state.isLoading)
        assertEquals(FilterSource.NONE, state.source)
    }

    @Test
    fun `Tippen aendert nur den Suchtext, nicht das Ergebnis`() = runTest {
        val holder = holder(FakeQueryParser { error("unbenutzt") })
        holder.onQueryChange("Frischmarkt")

        val state = holder.state.value
        assertEquals("Frischmarkt", state.query)
        assertEquals(4, state.result.count)
    }

    @Test
    fun `KI-Suche zeigt erst Ladeanzeige, dann das gefilterte Ergebnis`() = runTest {
        val parser = FakeQueryParser {
            delay(2.seconds)
            ParsedQuery(foodExpenses)
        }
        val holder = holder(parser)
        holder.onQueryChange("Was habe ich für Lebensmittel ausgegeben?")

        holder.search()
        assertTrue(holder.state.value.isLoading)

        advanceUntilIdle()
        val state = holder.state.value
        assertFalse(state.isLoading)
        assertEquals(FilterSource.AI, state.source)
        assertEquals(foodExpenses, state.filter)
        assertEquals(listOf(4, 2), state.result.transactions.map { it.id })
        assertEquals(-8_490, state.result.totalCents)
    }

    @Test
    fun `faellt die KI aus, antwortet die Stichwortsuche mit Hinweis`() = runTest {
        val holder = holder(FakeQueryParser { throw QueryParseException("Ollama ist nicht erreichbar.") })
        holder.onQueryChange("Wie viel bei Frischmarkt?")

        holder.search()
        advanceUntilIdle()

        val state = holder.state.value
        assertEquals(FilterSource.KEYWORD, state.source)
        assertEquals(listOf("frischmarkt"), state.filter.keywords)
        assertEquals(listOf(4, 2), state.result.transactions.map { it.id })
        assertEquals(listOf("Ollama ist nicht erreichbar."), state.notices)
    }

    @Test
    fun `findet die Stichwortsuche nichts, kommt ein Tipp dazu`() = runTest {
        val holder = holder(FakeQueryParser { throw QueryParseException("Ollama ist nicht erreichbar.") })
        holder.onQueryChange("Kletterhalle")

        holder.search()
        advanceUntilIdle()

        val state = holder.state.value
        assertEquals(0, state.result.count)
        assertEquals(listOf("Ollama ist nicht erreichbar.", SearchStateHolder.NO_KEYWORD_HITS), state.notices)
    }

    @Test
    fun `findet die KI nichts, gibt es keinen Stichwort-Tipp`() = runTest {
        val holder = holder(FakeQueryParser { ParsedQuery(SearchFilter(categories = setOf(Category.MIETE))) })
        holder.onQueryChange("Miete")

        holder.search()
        advanceUntilIdle()

        val state = holder.state.value
        assertEquals(0, state.result.count)
        assertEquals(emptyList(), state.notices)
    }

    @Test
    fun `waehrend einer Suche laesst sich kein Chip entfernen`() = runTest {
        val restaurant = SearchFilter(categories = setOf(Category.RESTAURANT))
        val parser = FakeQueryParser { query ->
            if (query == "langsam") {
                delay(10.seconds)
                ParsedQuery(restaurant)
            } else {
                ParsedQuery(foodExpenses)
            }
        }
        val holder = holder(parser)
        holder.onQueryChange("Lebensmittel")
        holder.search()
        advanceUntilIdle()
        val categoryChip = filterChips(holder.state.value.filter).first { it.label == "Lebensmittel" }

        holder.onQueryChange("langsam")
        holder.search()
        advanceTimeBy(1.seconds)
        holder.removeChip(categoryChip)

        // Der Chip der alten Suche ist noch da, aber das Entfernen hat nichts bewirkt.
        assertEquals(foodExpenses, holder.state.value.filter)
        advanceUntilIdle()
        assertEquals(restaurant, holder.state.value.filter)
    }

    @Test
    fun `leere Suche zeigt wieder alle Umsaetze, ohne die KI zu fragen`() = runTest {
        val parser = FakeQueryParser { ParsedQuery(foodExpenses) }
        val holder = holder(parser)
        holder.onQueryChange("Lebensmittel")
        holder.search()
        advanceUntilIdle()

        holder.onQueryChange("")
        holder.search()
        advanceUntilIdle()

        assertEquals(4, holder.state.value.result.count)
        assertEquals(FilterSource.NONE, holder.state.value.source)
        assertEquals(1, parser.calls)
    }

    @Test
    fun `clear leert Suchfeld, Filter und Hinweise und zeigt wieder alles`() = runTest {
        val parser = FakeQueryParser { throw QueryParseException("Ollama ist nicht erreichbar.") }
        val holder = holder(parser)
        holder.onQueryChange("Lebensmittel")
        holder.search()
        advanceUntilIdle()

        holder.clear()
        advanceUntilIdle()

        val state = holder.state.value
        assertEquals("", state.query)
        assertEquals(SearchFilter(), state.filter)
        assertEquals(4, state.result.count)
        assertEquals(FilterSource.NONE, state.source)
        assertEquals(emptyList(), state.notices)
        assertEquals(1, parser.calls)
    }

    @Test
    fun `Chip entfernen rechnet neu, ohne die KI erneut zu fragen`() = runTest {
        val parser = FakeQueryParser { ParsedQuery(foodExpenses) }
        val holder = holder(parser)
        holder.onQueryChange("Lebensmittel")
        holder.search()
        advanceUntilIdle()

        val categoryChip = filterChips(holder.state.value.filter).first { it.label == "Lebensmittel" }
        holder.removeChip(categoryChip)

        val state = holder.state.value
        assertEquals(SearchFilter(direction = Direction.EXPENSE), state.filter)
        assertEquals(listOf(4, 3, 2), state.result.transactions.map { it.id })
        assertEquals(1, parser.calls)
    }

    @Test
    fun `neue Suche bricht die laufende ab`() = runTest {
        val restaurant = SearchFilter(categories = setOf(Category.RESTAURANT))
        val parser = FakeQueryParser { query ->
            if (query == "langsam") {
                delay(10.seconds)
                ParsedQuery(restaurant)
            } else {
                ParsedQuery(foodExpenses)
            }
        }
        val holder = holder(parser)

        holder.onQueryChange("langsam")
        holder.search()
        advanceTimeBy(1.seconds)
        holder.onQueryChange("schnell")
        holder.search()
        advanceUntilIdle()

        // Die langsame Antwort darf das neuere Ergebnis nicht überschreiben.
        assertEquals(foodExpenses, holder.state.value.filter)
        assertFalse(holder.state.value.isLoading)
    }
}
