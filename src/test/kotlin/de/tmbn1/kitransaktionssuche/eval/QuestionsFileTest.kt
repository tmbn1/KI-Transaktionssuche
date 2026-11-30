package de.tmbn1.kitransaktionssuche.eval

import de.tmbn1.kitransaktionssuche.ai.PromptVersion
import de.tmbn1.kitransaktionssuche.ai.hasCriteria
import de.tmbn1.kitransaktionssuche.ai.validateFilter
import de.tmbn1.kitransaktionssuche.data.TransactionGenerator
import de.tmbn1.kitransaktionssuche.search.applyFilter
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerializationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Prüft eval/questions.json, damit die Messung auf soliden Erwartungen beruht. */
class QuestionsFileTest {

    // Gradle startet die Tests im Projektordner, deshalb passt der relative Pfad.
    private val questions = loadQuestions()

    @Test
    fun `50 Fragen, so viele je Art wie im Fahrplan, eindeutige IDs`() {
        val expectedCounts = mapOf(
            QuestionKind.ZEITRAUM to 10,
            QuestionKind.KATEGORIE to 10,
            QuestionKind.BETRAG to 5,
            QuestionKind.EMPFAENGER to 5,
            QuestionKind.KOMBINATION to 10,
            QuestionKind.UMGANGSSPRACHE to 5,
            QuestionKind.UNSINN to 5,
        )

        assertEquals(50, questions.size)
        assertEquals(expectedCounts, questions.groupingBy { it.kind }.eachCount())
        assertEquals(questions.size, questions.map { it.id }.toSet().size)
    }

    @Test
    fun `etwa zwei Drittel dev, ein Drittel test, in jeder Art`() {
        for ((kind, group) in questions.groupBy { it.kind }) {
            val test = group.count { it.split == Split.TEST }
            val dev = group.size - test
            // In jeder Art ist ein Drittel zurückgehalten, gerundet: 10 -> 3, 5 -> 2.
            assertEquals(Math.round(group.size / 3.0).toInt(), test, kind.name)
            assertTrue(dev > test, kind.name)
        }
    }

    @Test
    fun `nur Unsinn-Fragen haben keinen erwarteten Filter`() {
        for (question in questions) {
            if (question.kind == QuestionKind.UNSINN) {
                assertNull(question.expected, question.id)
            } else {
                assertNotNull(question.expected, question.id)
            }
        }
    }

    @Test
    fun `erwartete Filter bestehen die Pruefung ohne Hinweis und liegen nicht in der Zukunft`() {
        for (question in questions) {
            val expected = question.expected ?: continue
            val parsed = validateFilter(expected, question.today)

            assertEquals(emptyList(), parsed.notices, question.id)
            assertTrue(parsed.filter.hasCriteria(), question.id)
            expected.dateTo?.let { assertFalse(LocalDate.parse(it) > question.today, question.id) }
        }
    }

    @Test
    fun `jeder erwartete Filter findet mindestens einen Umsatz`() {
        // Sonst wäre „Ergebnis korrekt“ auch für einen Filter erfüllt, der einfach nichts findet.
        val generator = TransactionGenerator()
        for (question in questions) {
            val expected = question.expectedFilter ?: continue
            val hits = applyFilter(expected, generator.generate(endDate = question.today))

            assertTrue(hits.count > 0, question.id)
        }
    }

    @Test
    fun `keine Testfrage steht als Beispiel im Prompt`() {
        for (question in questions) {
            for (version in PromptVersion.entries) {
                val exampleQuestions = version.fewShotExamples(question.today).map { it.first.lowercase() }
                assertFalse(question.question.lowercase() in exampleQuestions, "${question.id} in $version")
            }
        }
    }

    @Test
    fun `Tippfehler in Feldnamen fallen beim Einlesen auf`() {
        val json = """[{ "id": "x", "kind": "BETRAG", "split": "dev", "today": "2026-11-18",
            "question": "q", "expected": { "minAmountEur": 5 } }]"""

        assertFailsWith<SerializationException> { parseQuestions(json) }
    }
}
