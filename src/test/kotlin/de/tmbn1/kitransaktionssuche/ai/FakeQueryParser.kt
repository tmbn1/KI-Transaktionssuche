package de.tmbn1.kitransaktionssuche.ai

import kotlinx.datetime.LocalDate

/**
 * Ersatz für das Sprachmodell in Tests: [answer] bestimmt, was `parse` liefert, wirft oder wie lange es dauert.
 */
class FakeQueryParser(
    private val answer: suspend (query: String) -> ParsedQuery,
) : QueryParser {

    /** Wie oft [parse] aufgerufen wurde. */
    var calls = 0
        private set

    override suspend fun parse(query: String, today: LocalDate): ParsedQuery {
        calls++
        return answer(query)
    }
}
