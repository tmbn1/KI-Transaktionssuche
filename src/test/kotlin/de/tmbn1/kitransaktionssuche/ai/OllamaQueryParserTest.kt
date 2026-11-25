package de.tmbn1.kitransaktionssuche.ai

import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.search.Aggregation
import de.tmbn1.kitransaktionssuche.search.Direction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Testet den Ollama-Client gegen einen simulierten Server (MockEngine), ohne echtes Modell. */
class OllamaQueryParserTest {

    private val today = LocalDate(2026, 11, 25)
    private val config = OllamaConfig(baseUrl = "http://ollama.test", model = "testmodell")

    private fun parserWith(handler: MockRequestHandler) =
        OllamaQueryParser(createOllamaHttpClient(MockEngine(handler)), config)

    /** So antwortet Ollama: Der Filter steckt als JSON-Text in `message.content`. */
    private fun ollamaResponse(content: String): String = buildJsonObject {
        put("model", "testmodell")
        putJsonObject("message") {
            put("role", "assistant")
            put("content", content)
        }
        put("done", true)
    }.toString()

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    @Test
    fun `Anfrage enthaelt Modell, Schema, stream false und Temperatur 0`() = runTest {
        var body: JsonObject? = null
        val parser = parserWith { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("http://ollama.test/api/chat", request.url.toString())
            body = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
            respond(ollamaResponse("""{"categories":["MIETE"]}"""), HttpStatusCode.OK, jsonHeaders)
        }

        parser.parse("Wie hoch war die Miete?", today)

        val sent = body!!
        assertEquals("testmodell", sent["model"]!!.jsonPrimitive.content)
        assertEquals(false, sent["stream"]!!.jsonPrimitive.boolean)
        assertEquals(false, sent["think"]!!.jsonPrimitive.boolean)
        assertEquals(0.0, sent["options"]!!.jsonObject["temperature"]!!.jsonPrimitive.double)
        assertEquals(filterSchema(), sent["format"])

        val messages = sent["messages"]!!.jsonArray.map { it.jsonObject }
        assertEquals("system", messages.first()["role"]!!.jsonPrimitive.content)
        assertEquals("user", messages.last()["role"]!!.jsonPrimitive.content)
        assertEquals("Wie hoch war die Miete?", messages.last()["content"]!!.jsonPrimitive.content)
    }

    @Test
    fun `gueltige Antwort wird zum geprueften Filter`() = runTest {
        val content = """
            {"categories":["LEBENSMITTEL"],"counterparty":null,"dateFrom":"2026-10-01","dateTo":"2026-10-31",
             "minAmountEuro":null,"maxAmountEuro":null,"direction":"EXPENSE","aggregation":"SUM"}
        """.trimIndent()
        val parser = parserWith { respond(ollamaResponse(content), HttpStatusCode.OK, jsonHeaders) }

        val parsed = parser.parse("Wie viel für Lebensmittel im Oktober?", today)

        val expected = SearchFilter(
            categories = setOf(Category.LEBENSMITTEL),
            dateFrom = LocalDate(2026, 10, 1),
            dateTo = LocalDate(2026, 10, 31),
            direction = Direction.EXPENSE,
            aggregation = Aggregation.SUM,
        )
        assertEquals(ParsedQuery(expected), parsed)
    }

    @Test
    fun `Antwort wird validiert`() = runTest {
        val parser = parserWith {
            respond(ollamaResponse("""{"dateFrom":"2026-10-31","dateTo":"2026-10-01"}"""), HttpStatusCode.OK, jsonHeaders)
        }

        val parsed = parser.parse("Oktober", today)

        assertEquals(SearchFilter(), parsed.filter)
        assertEquals(1, parsed.notices.size)
    }

    @Test
    fun `kein JSON in der Antwort ergibt QueryParseException`() = runTest {
        val parser = parserWith { respond(ollamaResponse("Gern! Hier ist dein Filter:"), HttpStatusCode.OK, jsonHeaders) }

        val error = assertFailsWith<QueryParseException> { parser.parse("Miete", today) }
        assertTrue(error.message!!.contains("unlesbare"))
    }

    @Test
    fun `falscher Typ im JSON ergibt QueryParseException`() = runTest {
        val parser = parserWith { respond(ollamaResponse("""{"categories":"MIETE"}"""), HttpStatusCode.OK, jsonHeaders) }

        assertFailsWith<QueryParseException> { parser.parse("Miete", today) }
    }

    @Test
    fun `fehlendes Modell nennt den Befehl zum Laden`() = runTest {
        val parser = parserWith {
            respond("""{"error":"model 'testmodell' not found"}""", HttpStatusCode.NotFound, jsonHeaders)
        }

        val error = assertFailsWith<QueryParseException> { parser.parse("Miete", today) }
        assertTrue(error.message!!.contains("ollama pull testmodell"))
    }

    @Test
    fun `Serverfehler ergibt QueryParseException`() = runTest {
        val parser = parserWith { respond("""{"error":"boom"}""", HttpStatusCode.InternalServerError, jsonHeaders) }

        val error = assertFailsWith<QueryParseException> { parser.parse("Miete", today) }
        assertTrue(error.message!!.contains("500"))
    }

    @Test
    fun `nicht erreichbares Ollama nennt den Startbefehl`() = runTest {
        val parser = parserWith { throw IOException("Connection refused") }

        val error = assertFailsWith<QueryParseException> { parser.parse("Miete", today) }
        assertTrue(error.message!!.contains("ollama serve"))
        assertTrue(error.message!!.contains("http://ollama.test"))
    }

    @Test
    fun `Konfiguration aus Umgebungsvariablen mit Standardwerten`() {
        assertEquals(OllamaConfig(), OllamaConfig.fromEnvironment { null })
        assertEquals(OllamaConfig(), OllamaConfig.fromEnvironment { "  " })

        val env = mapOf("OLLAMA_URL" to "http://rechner:1234/", "OLLAMA_MODEL" to "anderes:7b")
        assertEquals(OllamaConfig("http://rechner:1234", "anderes:7b"), OllamaConfig.fromEnvironment { env[it] })
    }
}
