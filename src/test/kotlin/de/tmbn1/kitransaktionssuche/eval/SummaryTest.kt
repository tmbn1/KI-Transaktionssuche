package de.tmbn1.kitransaktionssuche.eval

import de.tmbn1.kitransaktionssuche.ai.FilterSource
import de.tmbn1.kitransaktionssuche.ai.Interpretation
import de.tmbn1.kitransaktionssuche.ai.ModelFilter
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class SummaryTest {

    private fun result(
        kind: QuestionKind = QuestionKind.KATEGORIE,
        correct: Boolean = true,
        exact: Boolean = true,
        source: FilterSource = FilterSource.AI,
        wrongFields: Set<FilterField>? = emptySet(),
        duration: Duration = 1.seconds,
    ) = QuestionResult(
        question = EvalQuestion(
            id = "x",
            kind = kind,
            split = Split.DEV,
            today = LocalDate(2026, 11, 18),
            question = "x",
            expected = if (kind == QuestionKind.UNSINN) null else ModelFilter(),
        ),
        interpretation = Interpretation(SearchFilter(), source),
        duration = duration,
        resultCorrect = correct,
        exactMatch = exact,
        wrongFields = wrongFields,
    )

    @Test
    fun `Quoten fuer korrekt, exakt und je Art`() {
        val summary = summarize(
            listOf(
                result(),
                result(exact = false, wrongFields = setOf(FilterField.DIRECTION)),
                result(kind = QuestionKind.BETRAG, correct = false, exact = false, wrongFields = setOf(FilterField.MIN_AMOUNT)),
                result(kind = QuestionKind.BETRAG),
            ),
        )

        assertEquals(Rate(3, 4), summary.correctRate)
        assertEquals(Rate(2, 4), summary.exactRate)
        assertEquals(Rate(2, 2), summary.correctByKind[QuestionKind.KATEGORIE])
        assertEquals(Rate(1, 2), summary.correctByKind[QuestionKind.BETRAG])
    }

    @Test
    fun `Fallback-Quote ohne Unsinn-Fragen, Feldgenauigkeit nur ueber KI-Antworten`() {
        val summary = summarize(
            listOf(
                result(wrongFields = setOf(FilterField.DATE_FROM, FilterField.DATE_TO)),
                result(),
                result(source = FilterSource.KEYWORD, correct = false, exact = false, wrongFields = null),
                // Bei Unsinn ist der Fallback erwünscht und zählt nicht zur Fallback-Quote.
                result(kind = QuestionKind.UNSINN, source = FilterSource.KEYWORD, wrongFields = null),
            ),
        )

        assertEquals(Rate(1, 3), summary.fallbackRate)
        assertEquals(2, summary.fieldComparisons)
        assertEquals(Rate(1, 2), summary.fieldAccuracy[FilterField.DATE_FROM])
        assertEquals(Rate(2, 2), summary.fieldAccuracy[FilterField.CATEGORIES])
    }

    @Test
    fun `Median bei ungerader und gerader Anzahl und leerer Liste`() {
        assertEquals(2.seconds, median(listOf(3.seconds, 1.seconds, 2.seconds)))
        assertEquals(2500.milliseconds, median(listOf(4.seconds, 1.seconds, 2.seconds, 3.seconds)))
        assertEquals(Duration.ZERO, median(emptyList()))
    }

    @Test
    fun `Quote ohne Fragen ist 0`() {
        assertEquals(0.0, Rate(0, 0).fraction)
        assertEquals(0.25, Rate(1, 4).fraction)
    }
}
