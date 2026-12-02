package de.tmbn1.kitransaktionssuche.ai

import de.tmbn1.kitransaktionssuche.search.Aggregation
import de.tmbn1.kitransaktionssuche.search.KeywordQueryParser
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Woher der Filter stammt. */
enum class FilterSource {
    /** Keine Suche (leeres Suchfeld): alle Umsätze. */
    NONE,

    /** Vom Sprachmodell erzeugt und geprüft. */
    AI,

    /** Stichwortsuche, weil die KI nicht konnte. */
    KEYWORD,
}

/**
 * Ergebnis von [SmartSearch.interpret].
 *
 * @property notices Hinweise für den Nutzer: Warum die Stichwortsuche geantwortet hat oder
 *   welche Teile des KI-Filters verworfen wurden.
 */
data class Interpretation(
    val filter: SearchFilter,
    val source: FilterSource,
    val notices: List<String> = emptyList(),
)

/**
 * Macht aus dem Suchtext einen Filter: zuerst mit dem Sprachmodell, bei Fehler,
 * Zeitüberschreitung oder leerem Filter mit der Stichwortsuche.
 *
 * @param onAiFailure Bekommt die Exception, wenn die KI ausfällt (Fehler oder Zeitlimit), damit die
 *   technische Ursache nicht verloren geht. Der Nutzer sieht nur den verständlichen Hinweis.
 *   Standard: auf der Konsole ausgeben. `Throwable::printStackTrace` ist eine Funktionsreferenz,
 *   sie wird wie das Lambda `{ it.printStackTrace() }` verwendet.
 */
class SmartSearch(
    private val aiParser: QueryParser,
    private val keywordParser: KeywordQueryParser = KeywordQueryParser(),
    private val timeout: Duration = DEFAULT_TIMEOUT,
    private val onAiFailure: (Throwable) -> Unit = Throwable::printStackTrace,
) {
    suspend fun interpret(query: String, today: LocalDate): Interpretation {
        if (query.isBlank()) return Interpretation(SearchFilter(), FilterSource.NONE)

        val parsed = try {
            // withTimeout bricht den Block nach [timeout] ab, samt laufender HTTP-Anfrage.
            withTimeout(timeout) { aiParser.parse(query, today) }
        } catch (e: TimeoutCancellationException) {
            onAiFailure(e)
            return keywordFallback(query, today, "Die KI hat nicht innerhalb von ${timeout.inWholeSeconds} Sekunden geantwortet.")
        } catch (e: CancellationException) {
            // Wurde die Suche selbst abgebrochen (z. B. durch eine neue Suche), muss der Abbruch
            // weitergereicht werden. Sonst würde der folgende catch-Block ihn verschlucken.
            throw e
        } catch (e: QueryParseException) {
            onAiFailure(e)
            return keywordFallback(query, today, e.message ?: "Die KI-Suche ist fehlgeschlagen.")
        } catch (e: Exception) {
            onAiFailure(e)
            return keywordFallback(query, today, "Die KI-Suche ist fehlgeschlagen (${e::class.simpleName}).")
        }

        if (!parsed.filter.hasCriteria()) {
            return keywordFallback(query, today, "Die KI hat in der Frage keinen Filter erkannt.")
        }
        return Interpretation(parsed.filter, FilterSource.AI, parsed.notices)
    }

    private fun keywordFallback(query: String, today: LocalDate, reason: String) =
        Interpretation(keywordParser.parse(query, today), FilterSource.KEYWORD, listOf(reason))

    companion object {
        val DEFAULT_TIMEOUT: Duration = 20.seconds
    }
}

/** `true`, wenn der Filter mindestens ein Kriterium setzt. Die Auswertungsart zählt nicht als Kriterium. */
fun SearchFilter.hasCriteria(): Boolean = copy(aggregation = Aggregation.LIST) != SearchFilter()
