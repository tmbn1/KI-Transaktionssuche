package de.tmbn1.kitransaktionssuche.ui

import de.tmbn1.kitransaktionssuche.domain.Transaction
import de.tmbn1.kitransaktionssuche.search.KeywordQueryParser
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import de.tmbn1.kitransaktionssuche.search.SearchResult
import de.tmbn1.kitransaktionssuche.search.applyFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Alles, was die Suchoberfläche anzeigt. Unveränderlich: Jede Änderung erzeugt eine neue Kopie.
 *
 * @property query Der Text im Suchfeld.
 * @property filter Der Filter der zuletzt ausgeführten Suche.
 * @property result Das Ergebnis der zuletzt ausgeführten Suche.
 */
data class SearchUiState(
    val query: String,
    val filter: SearchFilter,
    val result: SearchResult,
)

/**
 * Hält den Zustand der Suchoberfläche und enthält die Logik dazu, aber keinen UI-Code.
 * So lässt sich das Verhalten ohne Fenster testen. Am Anfang sind alle Umsätze sichtbar.
 */
class SearchStateHolder(
    transactions: List<Transaction>,
    private val parser: KeywordQueryParser = KeywordQueryParser(),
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

    /** Der Nutzer hat den Text im Suchfeld geändert. Gesucht wird erst mit [search]. */
    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
    }

    /** Führt die Suche mit dem aktuellen Text aus dem Suchfeld aus. */
    fun search() {
        val filter = parser.parse(_state.value.query)
        val result = applyFilter(filter, transactions)
        _state.update { it.copy(filter = filter, result = result) }
    }
}
