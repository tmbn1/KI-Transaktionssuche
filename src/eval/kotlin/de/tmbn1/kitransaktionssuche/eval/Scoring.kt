package de.tmbn1.kitransaktionssuche.eval

import de.tmbn1.kitransaktionssuche.ai.FilterSource
import de.tmbn1.kitransaktionssuche.ai.Interpretation
import de.tmbn1.kitransaktionssuche.domain.Transaction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import de.tmbn1.kitransaktionssuche.search.applyFilter
import kotlin.time.Duration

/** Die Felder des Filters, für die die Genauigkeit einzeln gemessen wird. */
enum class FilterField(val label: String) {
    CATEGORIES("Kategorien"),
    COUNTERPARTY("Empfänger"),
    DATE_FROM("Datum von"),
    DATE_TO("Datum bis"),
    MIN_AMOUNT("Betrag min."),
    MAX_AMOUNT("Betrag max."),
    DIRECTION("Richtung"),
    AGGREGATION("Auswertung"),
    ;

    /** `true`, wenn [actual] und [expected] in diesem Feld übereinstimmen. Beim Empfänger zählt Groß-/Kleinschreibung nicht. */
    fun matches(actual: SearchFilter, expected: SearchFilter): Boolean = when (this) {
        CATEGORIES -> actual.categories == expected.categories
        COUNTERPARTY -> actual.counterparty.equals(expected.counterparty, ignoreCase = true)
        DATE_FROM -> actual.dateFrom == expected.dateFrom
        DATE_TO -> actual.dateTo == expected.dateTo
        MIN_AMOUNT -> actual.minAmountCents == expected.minAmountCents
        MAX_AMOUNT -> actual.maxAmountCents == expected.maxAmountCents
        DIRECTION -> actual.direction == expected.direction
        AGGREGATION -> actual.aggregation == expected.aggregation
    }
}

/** Alle Felder, in denen [actual] von [expected] abweicht. */
fun wrongFields(actual: SearchFilter, expected: SearchFilter): Set<FilterField> =
    FilterField.entries.filterNot { it.matches(actual, expected) }.toSet()

/**
 * Bewertung einer einzelnen Testfrage.
 *
 * @property resultCorrect Der Filter liefert dieselben Umsätze wie der erwartete. Bei Unsinn-Fragen:
 *   Die KI hat keinen Filter geliefert.
 * @property exactMatch Der KI-Filter stimmt in allen Feldern mit dem erwarteten überein.
 *   Bei Unsinn-Fragen gleich [resultCorrect].
 * @property wrongFields Die abweichenden Felder, wenn ein KI-Filter mit einem erwarteten Filter
 *   verglichen wurde; sonst `null` (Stichwortsuche hat geantwortet oder Unsinn-Frage).
 */
data class QuestionResult(
    val question: EvalQuestion,
    val interpretation: Interpretation,
    val duration: Duration,
    val resultCorrect: Boolean,
    val exactMatch: Boolean,
    val wrongFields: Set<FilterField>?,
) {
    val usedFallback: Boolean get() = interpretation.source == FilterSource.KEYWORD
}

/**
 * Bewertet die [interpretation] einer Frage. [transactions] sind die Testdaten zum `today` der Frage.
 * Reine Funktion, damit sie sich ohne Modell testen lässt.
 */
fun scoreQuestion(
    question: EvalQuestion,
    interpretation: Interpretation,
    duration: Duration,
    transactions: List<Transaction>,
): QuestionResult {
    val fromAi = interpretation.source == FilterSource.AI
    val expected = question.expectedFilter
        ?: return QuestionResult(question, interpretation, duration, !fromAi, !fromAi, wrongFields = null)

    val actualIds = applyFilter(interpretation.filter, transactions).transactions.map { it.id }
    val expectedIds = applyFilter(expected, transactions).transactions.map { it.id }
    val wrong = if (fromAi) wrongFields(interpretation.filter, expected) else null

    return QuestionResult(
        question = question,
        interpretation = interpretation,
        duration = duration,
        resultCorrect = actualIds == expectedIds,
        exactMatch = wrong != null && wrong.isEmpty(),
        wrongFields = wrong,
    )
}
