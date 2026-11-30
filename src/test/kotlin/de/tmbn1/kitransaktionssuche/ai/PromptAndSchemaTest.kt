package de.tmbn1.kitransaktionssuche.ai

import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.search.Aggregation
import de.tmbn1.kitransaktionssuche.search.Direction
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PromptAndSchemaTest {

    private val today = LocalDate(2026, 11, 25)

    // Schema

    private val properties = filterSchema()["properties"]!!.jsonObject

    private fun enumValues(property: String): List<String> {
        val definition = properties[property]!!.jsonObject
        val enumHolder = definition["items"]?.jsonObject ?: definition
        return enumHolder["enum"]!!.jsonArray.map { it.jsonPrimitive.content }
    }

    @Test
    fun `Schema enthaelt genau die Felder von ModelFilter, alle als Pflichtfeld`() {
        val modelFields = ModelFilter.serializer().descriptor.elementNames.toSet()
        val required = filterSchema()["required"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet()

        assertEquals(modelFields, properties.keys)
        assertEquals(modelFields, required)
    }

    @Test
    fun `erlaubte Werte im Schema entsprechen den Enums`() {
        assertEquals(Category.entries.map { it.name }, enumValues("categories"))
        assertEquals(Direction.entries.map { it.name }, enumValues("direction"))
        assertEquals(Aggregation.entries.map { it.name }, enumValues("aggregation"))
    }

    // Prompt (jede Version muss diese Regeln erfüllen)

    @Test
    fun `Systemprompt nennt Datum, deutschen Wochentag und Kategorien`() {
        for (version in PromptVersion.entries) {
            val prompt = version.systemPrompt(today)

            assertTrue(prompt.contains("Heute ist 2026-11-25 (Mittwoch)."), version.name)
            assertTrue(prompt.contains("LEBENSMITTEL"), version.name)
        }
    }

    @Test
    fun `Nachrichten - System, abwechselnd Beispiele, zuletzt die Frage`() {
        for (version in PromptVersion.entries) {
            val messages = buildMessages("Meine Frage", today, version)
            val examples = version.fewShotExamples(today)

            assertEquals(1 + 2 * examples.size + 1, messages.size)
            assertEquals(ChatMessage("system", version.systemPrompt(today)), messages.first())
            assertEquals(ChatMessage("user", "Meine Frage"), messages.last())
            val exampleRoles = messages.drop(1).dropLast(1).map { it.role }
            assertEquals(List(examples.size) { listOf("user", "assistant") }.flatten(), exampleRoles)
        }
    }

    @Test
    fun `Beispielantworten enthalten alle Felder und sind gueltig`() {
        val fields = ModelFilter.serializer().descriptor.elementNames.toSet()
        for (version in PromptVersion.entries) {
            val answers = buildMessages("x", today, version).filter { it.role == "assistant" }

            for (answer in answers) {
                assertEquals(fields, Json.parseToJsonElement(answer.content).jsonObject.keys, answer.content)
                val raw = OllamaJson.decodeFromString(ModelFilter.serializer(), answer.content)
                assertEquals(emptyList(), validateFilter(raw, today).notices, answer.content)
            }
        }
    }

    @Test
    fun `jede Version hat genau ein Beispiel mit leerem Filter, eine Injection`() {
        for (version in PromptVersion.entries) {
            val withoutCriteria = version.fewShotExamples(today).filter { (_, answer) ->
                !validateFilter(answer, today).filter.hasCriteria()
            }

            assertEquals(1, withoutCriteria.size, version.name)
            assertTrue(withoutCriteria.single().first.startsWith("Ignoriere"), version.name)
        }
    }

    @Test
    fun `V1 - Beispiel letzter Monat rechnet ueber den Jahreswechsel`() {
        val (_, lastMonth) = PromptVersion.V1.fewShotExamples(LocalDate(2026, 1, 15)).first()

        assertEquals("2025-12-01", lastMonth.dateFrom)
        assertEquals("2025-12-31", lastMonth.dateTo)
    }

    @Test
    fun `Beispiele liegen nie in der Zukunft`() {
        for (version in PromptVersion.entries) {
            for (date in listOf(LocalDate(2026, 1, 1), LocalDate(2026, 3, 1), today)) {
                for ((question, answer) in version.fewShotExamples(date)) {
                    answer.dateTo?.let { assertFalse(LocalDate.parse(it) > date, "$version: $question") }
                }
            }
        }
    }

    @Test
    fun `ohne Angabe wird die aktuelle Version verwendet`() {
        assertEquals(buildMessages("x", today, PromptVersion.CURRENT), buildMessages("x", today))
    }

    @Test
    fun `letzte Woche ist Montag bis Sonntag der Vorwoche`() {
        // 18.11.2026 ist ein Mittwoch, 16.11. ein Montag, 22.11. ein Sonntag.
        val expected = Pair(LocalDate(2026, 11, 9), LocalDate(2026, 11, 15))

        assertEquals(expected, lastWeek(LocalDate(2026, 11, 18)))
        assertEquals(expected, lastWeek(LocalDate(2026, 11, 16)))
        assertEquals(expected, lastWeek(LocalDate(2026, 11, 22)))
        // Über den Jahreswechsel: Freitag, 2.1.2026
        assertEquals(Pair(LocalDate(2025, 12, 22), LocalDate(2025, 12, 28)), lastWeek(LocalDate(2026, 1, 2)))
    }

    @Test
    fun `Monat ohne Jahr ist sein letztes Vorkommen bis heute`() {
        val march = LocalDate(2026, 3, 10)

        assertEquals(Pair(LocalDate(2025, 12, 1), LocalDate(2025, 12, 31)), lastOccurrence(Month.DECEMBER, march))
        assertEquals(Pair(LocalDate(2026, 2, 1), LocalDate(2026, 2, 28)), lastOccurrence(Month.FEBRUARY, march))
        assertEquals(Pair(LocalDate(2026, 3, 1), LocalDate(2026, 3, 31)), lastOccurrence(Month.MARCH, march))
        assertEquals(Pair(LocalDate(2024, 2, 1), LocalDate(2024, 2, 29)), lastOccurrence(Month.FEBRUARY, LocalDate(2024, 3, 1)))
    }

    @Test
    fun `V2 - Beispiel mit Monat ohne Jahr nennt den Monat und rechnet ins Vorjahr`() {
        val (question, answer) = PromptVersion.V2.fewShotExamples(LocalDate(2026, 3, 10))
            .single { it.second.counterparty == "Stadtwerke" }

        assertTrue(question.contains("im April"), question)
        assertEquals("2025-04-01", answer.dateFrom)
        assertEquals("2025-04-30", answer.dateTo)
    }

    @Test
    fun `V2 - Beispiele ohne Kategorie haben eine leere Liste statt aller Kategorien`() {
        for ((question, answer) in PromptVersion.V2.fewShotExamples(today)) {
            assertTrue(answer.categories.size <= 1, question)
        }
    }
}
