package de.tmbn1.kitransaktionssuche.eval

import de.tmbn1.kitransaktionssuche.ai.FakeQueryParser
import de.tmbn1.kitransaktionssuche.ai.FilterSource
import de.tmbn1.kitransaktionssuche.ai.Interpretation
import de.tmbn1.kitransaktionssuche.ai.ModelFilter
import de.tmbn1.kitransaktionssuche.ai.ParsedQuery
import de.tmbn1.kitransaktionssuche.ai.PromptVersion
import de.tmbn1.kitransaktionssuche.ai.QueryParseException
import de.tmbn1.kitransaktionssuche.ai.SmartSearch
import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.domain.Transaction
import de.tmbn1.kitransaktionssuche.search.Direction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class EvaluationTest {

    private val food = EvalQuestion(
        id = "kat-x", kind = QuestionKind.KATEGORIE, split = Split.DEV, today = LocalDate(2026, 11, 18),
        question = "Alle Lebensmittel",
        expected = ModelFilter(categories = listOf("LEBENSMITTEL"), direction = "EXPENSE"),
    )
    private val nonsense = EvalQuestion(
        id = "unsinn-x", kind = QuestionKind.UNSINN, split = Split.TEST, today = LocalDate(2026, 1, 20),
        question = "Wie wird das Wetter?", expected = null,
    )

    @Test
    fun `fuehrt jede Frage ueber SmartSearch aus, misst die Zeit und bewertet`() = runTest {
        // TestTimeSource ist eine Uhr, die nur weiterläuft, wenn man sie vorstellt.
        val clock = TestTimeSource()
        val fake = FakeQueryParser { query ->
            clock += 3.seconds
            if (query == nonsense.question) throw QueryParseException("kein Filter")
            ParsedQuery(SearchFilter(categories = setOf(Category.LEBENSMITTEL), direction = Direction.EXPENSE))
        }
        val progress = mutableListOf<String>()

        val results = runEvaluation(listOf(food, nonsense), SmartSearch(fake, onAiFailure = {}), timeSource = clock) { index, result ->
            progress += "$index:${result.question.id}"
        }

        assertEquals(listOf("0:kat-x", "1:unsinn-x"), progress)
        assertEquals(2, fake.calls)
        assertEquals(listOf(3.seconds, 3.seconds), results.map { it.duration })

        val (foodResult, nonsenseResult) = results
        assertTrue(foodResult.resultCorrect && foodResult.exactMatch)
        assertEquals(FilterSource.KEYWORD, nonsenseResult.interpretation.source)
        assertTrue(nonsenseResult.resultCorrect)
    }

    @Test
    fun `Bericht enthaelt Vergleichstabelle, jede Frage und die Abweichungen`() {
        val groceries = listOf(
            Transaction(1, LocalDate(2026, 11, 2), -2_340, "Frischmarkt Nord", "Kartenzahlung", Category.LEBENSMITTEL),
        )
        val wrong = scoreQuestion(
            food, interpretationOf(SearchFilter(categories = setOf(Category.RESTAURANT))), 2.seconds, groceries,
        )
        val right = scoreQuestion(nonsense, keywordInterpretation(), 1.seconds, emptyList())

        val report = renderReport(RunInfo("V1", "modell:4b", "dev", "2026-11-27"), listOf(wrong, right))

        assertContains(report, "# Evaluation: Prompt V1, modell:4b, dev")
        assertContains(report, "| Prompt V1, modell:4b | 50 % (1/2) | 50 % (1/2) | 0 % (0/1) | 1,5 s |")
        assertContains(report, "| kat-x | Alle Lebensmittel |")
        assertContains(report, "**kat-x**")
        assertContains(report, "- erwartet: Kategorien LEBENSMITTEL, EXPENSE")
        assertContains(report, "- erhalten (KI): Kategorien RESTAURANT")
        assertFalse(report.contains("**unsinn-x**"), "richtige Antworten stehen nicht bei den Abweichungen")
    }

    @Test
    fun `describe nennt nur gesetzte Felder`() {
        assertEquals("(leer)", SearchFilter().describe())
        assertEquals(
            "Empfänger „Stadtwerke“, Zeitraum 2026-10-01 bis …, ab 50,00 €",
            SearchFilter(counterparty = "Stadtwerke", dateFrom = LocalDate(2026, 10, 1), minAmountCents = 5_000).describe(),
        )
    }

    @Test
    fun `Kommandozeile - Standardwerte und alle Optionen`() {
        assertEquals(EvalOptions(), parseEvalOptions(emptyList()))

        val options = parseEvalOptions(listOf("--prompt", "v1", "--split", "alle", "--model", "anderes:3b"))

        assertEquals(PromptVersion.V1, options.prompt)
        assertNull(options.split)
        assertEquals("alle", options.splitName)
        assertEquals("anderes:3b", options.model)
        assertEquals(Path.of("eval", "questions.json"), options.questionsFile)
        assertEquals(Split.TEST, parseEvalOptions(listOf("--split", "test")).split)
    }

    @Test
    fun `Kommandozeile - Fehler werden gemeldet`() {
        assertFailsWith<IllegalArgumentException> { parseEvalOptions(listOf("--prompt")) }
        assertFailsWith<IllegalArgumentException> { parseEvalOptions(listOf("--prompt", "V9")) }
        assertFailsWith<IllegalArgumentException> { parseEvalOptions(listOf("--split", "train")) }
        assertFailsWith<IllegalArgumentException> { parseEvalOptions(listOf("--temperatur", "1")) }
    }

    private fun interpretationOf(filter: SearchFilter) =
        Interpretation(filter, FilterSource.AI)

    private fun keywordInterpretation() =
        Interpretation(SearchFilter(keywords = listOf("wetter")), FilterSource.KEYWORD)
}
