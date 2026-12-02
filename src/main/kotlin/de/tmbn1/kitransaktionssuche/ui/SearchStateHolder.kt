package de.tmbn1.kitransaktionssuche.ui

import de.tmbn1.kitransaktionssuche.ai.FilterSource
import de.tmbn1.kitransaktionssuche.ai.SmartSearch
import de.tmbn1.kitransaktionssuche.domain.Transaction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import de.tmbn1.kitransaktionssuche.search.SearchResult
import de.tmbn1.kitransaktionssuche.search.applyFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/**
 * Alles, was die Suchoberfläche anzeigt. Unveränderlich: Jede Änderung erzeugt eine neue Kopie.
 *
 * @property query Der Text im Suchfeld.
 * @property filter Der aktive Filter (nach der Suche, ggf. ohne vom Nutzer entfernte Chips).
 * @property result Das Ergebnis für [filter].
 * @property isLoading Eine Suche läuft gerade.
 * @property source Woher [filter] stammt (KI, Stichwortsuche oder keine Suche).
 * @property notices Hinweise zur letzten Suche, z. B. warum die Stichwortsuche geantwortet hat.
 */
data class SearchUiState(
    val query: String,
    val filter: SearchFilter,
    val result: SearchResult,
    val isLoading: Boolean = false,
    val source: FilterSource = FilterSource.NONE,
    val notices: List<String> = emptyList(),
)

/**
 * Hält den Zustand der Suchoberfläche und enthält die Logik dazu, aber keinen UI-Code.
 * So lässt sich das Verhalten ohne Fenster testen. Am Anfang sind alle Umsätze sichtbar.
 *
 * @param scope Hier laufen die Suchen als Coroutines; in der App an das Fenster gebunden, im Test die TestScope.
 * @param today Liefert das heutige Datum; als Funktion, damit es auch nach Mitternacht stimmt.
 */
class SearchStateHolder(
    transactions: List<Transaction>,
    private val smartSearch: SmartSearch,
    private val scope: CoroutineScope,
    private val today: () -> LocalDate,
) {
    /** Neueste Umsätze zuerst, so wie man es aus Banking-Apps kennt. */
    private val transactions = transactions.sortedByDescending { it.date }

    // Privat veränderbar, nach außen nur lesbar.
    private val _state = MutableStateFlow(
        SearchUiState(
            query = "",
            filter = SearchFilter(),
            result = applyFilter(SearchFilter(), this.transactions),
        ),
    )
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    /** Die gerade laufende Suche, damit eine neue Suche sie abbrechen kann. */
    private var searchJob: Job? = null

    /** Der Nutzer hat den Text im Suchfeld geändert. Gesucht wird erst mit [search]. */
    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
    }

    /**
     * Startet die Suche mit dem aktuellen Text aus dem Suchfeld. Kehrt sofort zurück;
     * das Ergebnis kommt später über [state]. Eine noch laufende Suche wird abgebrochen.
     */
    fun search() {
        val query = _state.value.query
        searchJob?.cancel()
        _state.update { it.copy(isLoading = true) }
        // launch startet eine Coroutine: Der Block läuft im Hintergrund weiter, die Oberfläche bleibt bedienbar.
        searchJob = scope.launch {
            val interpretation = smartSearch.interpret(query, today())
            val result = applyFilter(interpretation.filter, transactions)
            // Findet die Stichwortsuche nichts, liegt es oft an der Formulierung: Tipp anhängen.
            val notices = if (interpretation.source == FilterSource.KEYWORD && result.count == 0) {
                interpretation.notices + NO_KEYWORD_HITS
            } else {
                interpretation.notices
            }
            _state.update {
                it.copy(
                    filter = interpretation.filter,
                    result = result,
                    isLoading = false,
                    source = interpretation.source,
                    notices = notices,
                )
            }
        }
    }

    /** Leert das Suchfeld und zeigt wieder alle Umsätze (Esc im Suchfeld). Fragt die KI nicht. */
    fun clear() {
        onQueryChange("")
        search()
    }

    /**
     * Entfernt ein Kriterium aus dem aktiven Filter und rechnet neu, ohne die KI erneut zu fragen.
     * Während einer Suche passiert nichts: Ihr Ergebnis würde die Änderung gleich wieder überschreiben.
     */
    fun removeChip(chip: FilterChip) {
        _state.update {
            if (it.isLoading) return@update it
            val filter = chip.remove(it.filter)
            it.copy(filter = filter, result = applyFilter(filter, transactions))
        }
    }

    companion object {
        /** Tipp, wenn die Stichwortsuche keinen Umsatz findet. */
        const val NO_KEYWORD_HITS =
            "Die Stichwortsuche hat nichts gefunden. Probiere einzelne Begriffe wie „Stadtwerke“ oder „Kino“."
    }
}
