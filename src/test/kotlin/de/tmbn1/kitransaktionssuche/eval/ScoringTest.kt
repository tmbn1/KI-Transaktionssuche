package de.tmbn1.kitransaktionssuche.eval

import de.tmbn1.kitransaktionssuche.ai.FilterSource
import de.tmbn1.kitransaktionssuche.ai.Interpretation
import de.tmbn1.kitransaktionssuche.ai.ModelFilter
import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.domain.Transaction
import de.tmbn1.kitransaktionssuche.search.Aggregation
import de.tmbn1.kitransaktionssuche.search.Direction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class ScoringTest {

    private val today = LocalDate(2026, 11, 18)

    private val transactions = listOf(
        Transaction(1, LocalDate(2026, 10, 2), -2_340, "Frischmarkt Nord", "Kartenzahlung", Category.LEBENSMITTEL),
        Transaction(2, LocalDate(2026, 10, 5), -8_400, "Stadtwerke Musterstadt", "Abschlag Strom", Category.SONSTIGES),
        Transaction(3, LocalDate(2026, 11, 1), 285_000, "Musterfirma Beispiel GmbH", "Gehalt", Category.GEHALT),
        Transaction(4, LocalDate(2026, 11, 3), -1_500, "Trattoria Sonnenhof", "Kartenzahlung", Category.RESTAURANT),
    )

    private val foodQuestion = question(
        ModelFilter(categories = listOf("LEBENSMITTEL"), direction = "EXPENSE", aggregation = "SUM"),
    )

    private fun question(expected: ModelFilter?, kind: QuestionKind = QuestionKind.KATEGORIE) =
        EvalQuestion("q-01", kind, Split.DEV, today, "Frage", expected)

    private fun score(question: EvalQuestion, filter: SearchFilter, source: FilterSource = FilterSource.AI) =
        scoreQuestion(question, Interpretation(filter, source), 2.seconds, transactions)

    @Test
    fun `gleicher Filter ist korrekt und exakt`() {
        val filter = SearchFilter(
            categories = setOf(Category.LEBENSMITTEL),
            direction = Direction.EXPENSE,
            aggregation = Aggregation.SUM,
        )

        val result = score(foodQuestion, filter)

        assertTrue(result.resultCorrect)
        assertTrue(result.exactMatch)
        assertEquals(emptySet(), result.wrongFields)
        assertEquals(2.seconds, result.duration)
    }

    @Test
    fun `andere Felder mit denselben Umsaetzen sind korrekt, aber nicht exakt`() {
        // ANY statt EXPENSE und LIST statt SUM: Es gibt nur Lebensmittel-Ausgaben, also dieselben Treffer.
        val result = score(foodQuestion, SearchFilter(categories = setOf(Category.LEBENSMITTEL)))

        assertTrue(result.resultCorrect)
        assertFalse(result.exactMatch)
        assertEquals(setOf(FilterField.DIRECTION, FilterField.AGGREGATION), result.wrongFields)
    }

    @Test
    fun `falsche Umsaetze sind nicht korrekt`() {
        val result = score(foodQuestion, SearchFilter(categories = setOf(Category.RESTAURANT)))

        assertFalse(result.resultCorrect)
        assertTrue(FilterField.CATEGORIES in result.wrongFields!!)
    }

    @Test
    fun `Empfaenger wird ohne Gross- und Kleinschreibung verglichen`() {
        val question = question(ModelFilter(counterparty = "Stadtwerke"), QuestionKind.EMPFAENGER)

        val result = score(question, SearchFilter(counterparty = "stadtwerke"))

        assertTrue(result.exactMatch)
    }

    @Test
    fun `erwarteter Filter wird wie eine Modellantwort geprueft, auch das Datum`() {
        // „diesen Monat“: dateTo 30.11. wird bei beiden auf heute (18.11.) begrenzt.
        val question = question(ModelFilter(dateFrom = "2026-11-01", dateTo = "2026-11-30"), QuestionKind.ZEITRAUM)

        val result = score(question, SearchFilter(dateFrom = LocalDate(2026, 11, 1), dateTo = today))

        assertTrue(result.exactMatch)
    }

    @Test
    fun `Stichwortsuche wird nach Umsaetzen bewertet, aber nie als exakt und ohne Feldvergleich`() {
        val result = score(foodQuestion, SearchFilter(keywords = listOf("frischmarkt")), FilterSource.KEYWORD)

        assertTrue(result.resultCorrect)
        assertFalse(result.exactMatch)
        assertNull(result.wrongFields)
        assertTrue(result.usedFallback)
    }

    @Test
    fun `Unsinn - Stichwortsuche ist richtig, ein KI-Filter falsch`() {
        val nonsense = question(expected = null, kind = QuestionKind.UNSINN)

        val fallback = score(nonsense, SearchFilter(keywords = listOf("wetter")), FilterSource.KEYWORD)
        val aiFilter = score(nonsense, SearchFilter(minAmountCents = 50_000))

        assertTrue(fallback.resultCorrect && fallback.exactMatch)
        assertFalse(aiFilter.resultCorrect || aiFilter.exactMatch)
        assertNull(fallback.wrongFields)
        assertNull(aiFilter.wrongFields)
    }

    @Test
    fun `wrongFields findet jedes abweichende Feld`() {
        val expected = SearchFilter()
        val actual = SearchFilter(
            categories = setOf(Category.MIETE),
            counterparty = "x",
            dateFrom = today,
            dateTo = today,
            minAmountCents = 1,
            maxAmountCents = 2,
            direction = Direction.INCOME,
            aggregation = Aggregation.COUNT,
        )

        assertEquals(FilterField.entries.toSet(), wrongFields(actual, expected))
        assertEquals(emptySet(), wrongFields(expected, expected))
    }
}
