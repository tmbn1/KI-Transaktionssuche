package de.tmbn1.kitransaktionssuche.ai

import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.datetime.LocalDate

/**
 * Übersetzt eine Frage in natürlicher Sprache in einen [SearchFilter].
 *
 * Als Interface, damit Tests statt des echten Sprachmodells einen Fake verwenden können.
 * `suspend`: Die Antwort kann dauern; die Funktion wartet, ohne den Thread zu blockieren.
 */
interface QueryParser {

    /**
     * @param today Bezugsdatum für relative Angaben wie „letzten Monat“.
     * @throws QueryParseException wenn keine brauchbare Antwort zustande kommt.
     */
    suspend fun parse(query: String, today: LocalDate): ParsedQuery
}

/**
 * Ein geprüfter Filter plus Hinweise für den Nutzer, z. B. dass ein ungültiger Zeitraum verworfen wurde.
 */
data class ParsedQuery(
    val filter: SearchFilter,
    val notices: List<String> = emptyList(),
)

/**
 * Die KI-Suche ist gescheitert. [message] ist ein verständlicher Text für die Oberfläche.
 */
class QueryParseException(message: String, cause: Throwable? = null) : Exception(message, cause)
