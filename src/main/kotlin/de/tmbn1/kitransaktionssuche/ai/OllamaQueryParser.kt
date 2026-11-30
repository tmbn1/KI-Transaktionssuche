package de.tmbn1.kitransaktionssuche.ai

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.io.IOException

/**
 * JSON-Einstellungen für die Kommunikation mit Ollama.
 * - `ignoreUnknownKeys`: Ollamas Antwort enthält viele Felder, die wir nicht brauchen.
 * - `encodeDefaults`: Felder mit Standardwert trotzdem schreiben (für die Few-Shot-Beispiele,
 *   die laut Schema immer alle Felder enthalten müssen).
 */
val OllamaJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/** Wo Ollama läuft und welches Modell gefragt wird. */
data class OllamaConfig(
    val baseUrl: String = DEFAULT_URL,
    val model: String = DEFAULT_MODEL,
) {
    companion object {
        const val DEFAULT_URL = "http://localhost:11434"
        const val DEFAULT_MODEL = "qwen3.5:4b"

        /**
         * Liest `OLLAMA_URL` und `OLLAMA_MODEL`; fehlt eine Variable, gilt der Standardwert.
         * [getEnv] ist austauschbar, damit sich das ohne echte Umgebungsvariablen testen lässt.
         */
        fun fromEnvironment(getEnv: (String) -> String? = System::getenv) = OllamaConfig(
            baseUrl = getEnv("OLLAMA_URL")?.trim()?.trimEnd('/')?.ifEmpty { null } ?: DEFAULT_URL,
            model = getEnv("OLLAMA_MODEL")?.trim()?.ifEmpty { null } ?: DEFAULT_MODEL,
        )
    }
}

/**
 * HTTP-Client für Ollama. [engine] ist im Test eine `MockEngine`, in der App CIO.
 * `expectSuccess = true`: Antworten mit Fehlerstatus (z. B. 404) werfen eine Exception.
 */
fun createOllamaHttpClient(engine: HttpClientEngine = CIO.create()): HttpClient = HttpClient(engine) {
    expectSuccess = true
    install(ContentNegotiation) { json(OllamaJson) }
}

/**
 * Fragt ein lokales Sprachmodell über Ollamas `/api/chat` nach dem Filter und prüft ihn mit [validateFilter].
 *
 * Kein eigenes Zeitlimit: Das setzt der Aufrufer ([SmartSearch]) mit `withTimeout`,
 * wodurch auch die laufende HTTP-Anfrage abgebrochen wird.
 *
 * @param promptVersion Welcher Prompt verwendet wird; die Evaluation vergleicht damit mehrere Versionen.
 */
class OllamaQueryParser(
    private val httpClient: HttpClient,
    private val config: OllamaConfig = OllamaConfig(),
    private val promptVersion: PromptVersion = PromptVersion.CURRENT,
) : QueryParser {

    override suspend fun parse(query: String, today: LocalDate): ParsedQuery {
        val response = sendChat(buildRequest(query, today))
        val raw = try {
            OllamaJson.decodeFromString(ModelFilter.serializer(), response.message.content)
        } catch (e: IllegalArgumentException) {
            // SerializationException ist eine Unterklasse von IllegalArgumentException.
            throw QueryParseException("Die KI hat eine unlesbare Antwort geliefert.", e)
        }
        return validateFilter(raw, today)
    }

    internal fun buildRequest(query: String, today: LocalDate) = ChatRequest(
        model = config.model,
        messages = buildMessages(query, today, promptVersion),
        stream = false,
        think = false,
        format = filterSchema(),
        options = ChatOptions(temperature = 0.0),
    )

    /** Schickt die Anfrage und übersetzt technische Fehler in verständliche [QueryParseException]s. */
    private suspend fun sendChat(request: ChatRequest): ChatResponse =
        try {
            httpClient.post("${config.baseUrl}/api/chat") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.body()
        } catch (e: ClientRequestException) {
            // 4xx; Ollama antwortet mit 404, wenn das Modell nicht geladen ist.
            if (e.response.status == HttpStatusCode.NotFound) {
                throw QueryParseException(
                    "Das Modell ${config.model} fehlt. Lade es mit: ollama pull ${config.model}",
                    e,
                )
            }
            throw QueryParseException("Ollama hat die Anfrage abgelehnt (Status ${e.response.status.value}).", e)
        } catch (e: ResponseException) {
            throw QueryParseException("Ollama meldet einen Fehler (Status ${e.response.status.value}).", e)
        } catch (e: IOException) {
            throw QueryParseException(
                "Ollama ist unter ${config.baseUrl} nicht erreichbar. Starte es mit: ollama serve",
                e,
            )
        }
}

// Datenklassen für Ollamas /api/chat (nur die Felder, die wir brauchen).

@Serializable
data class ChatMessage(val role: String, val content: String)

/**
 * @property stream `false`: die ganze Antwort auf einmal statt Stück für Stück.
 * @property think `false`: Denkmodus des Modells aus; wir brauchen nur das JSON, und es geht schneller.
 * @property format JSON-Schema, an das sich die Antwort halten muss.
 */
@Serializable
data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val stream: Boolean,
    val think: Boolean,
    val format: JsonObject,
    val options: ChatOptions,
)

/** @property temperature 0 = möglichst gleiche Antwort auf gleiche Frage. */
@Serializable
data class ChatOptions(val temperature: Double)

@Serializable
data class ChatResponse(val message: ChatMessage)
