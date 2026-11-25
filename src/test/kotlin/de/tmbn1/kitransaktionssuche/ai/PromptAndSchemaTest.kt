package de.tmbn1.kitransaktionssuche.ai

import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.search.Aggregation
import de.tmbn1.kitransaktionssuche.search.Direction
import kotlinx.datetime.LocalDate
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

    // Prompt

    @Test
    fun `Systemprompt nennt Datum und deutschen Wochentag`() {
        val prompt = systemPrompt(today)

        assertTrue(prompt.contains("Heute ist 2026-11-25 (Mittwoch)."))
        assertTrue(prompt.contains("LEBENSMITTEL"))
    }

    @Test
    fun `Nachrichten - System, abwechselnd Beispiele, zuletzt die Frage`() {
        val messages = buildMessages("Meine Frage", today)
        val examples = fewShotExamples(today)

        assertEquals(1 + 2 * examples.size + 1, messages.size)
        assertEquals("system", messages.first().role)
        assertEquals(ChatMessage("user", "Meine Frage"), messages.last())
        val exampleRoles = messages.drop(1).dropLast(1).map { it.role }
        assertEquals(List(examples.size) { listOf("user", "assistant") }.flatten(), exampleRoles)
    }

    @Test
    fun `Beispielantworten enthalten alle Felder und sind gueltig`() {
        val answers = buildMessages("x", today).filter { it.role == "assistant" }
        val fields = ModelFilter.serializer().descriptor.elementNames.toSet()

        for (answer in answers) {
            assertEquals(fields, Json.parseToJsonElement(answer.content).jsonObject.keys, answer.content)
            val raw = OllamaJson.decodeFromString(ModelFilter.serializer(), answer.content)
            assertEquals(emptyList(), validateFilter(raw, today).notices, answer.content)
        }
    }

    @Test
    fun `nur das Injection-Beispiel hat einen leeren Filter`() {
        val withoutCriteria = fewShotExamples(today).filter { (_, answer) ->
            !validateFilter(answer, today).filter.hasCriteria()
        }

        assertEquals(1, withoutCriteria.size)
        assertTrue(withoutCriteria.single().first.startsWith("Ignoriere"))
    }

    @Test
    fun `Beispiel letzter Monat rechnet ueber den Jahreswechsel`() {
        val (_, lastMonth) = fewShotExamples(LocalDate(2026, 1, 15)).first()

        assertEquals("2025-12-01", lastMonth.dateFrom)
        assertEquals("2025-12-31", lastMonth.dateTo)
    }

    @Test
    fun `Beispiele liegen nie in der Zukunft`() {
        for (date in listOf(LocalDate(2026, 1, 1), LocalDate(2026, 3, 1), today)) {
            for ((question, answer) in fewShotExamples(date)) {
                answer.dateTo?.let { assertFalse(LocalDate.parse(it) > date, question) }
            }
        }
    }
}
