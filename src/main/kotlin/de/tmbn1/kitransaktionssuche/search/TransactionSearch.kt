package de.tmbn1.kitransaktionssuche.search

import de.tmbn1.kitransaktionssuche.domain.Transaction
import kotlin.math.abs

/**
 * Ergebnis einer Suche.
 *
 * @property transactions Die Treffer in der Reihenfolge der Eingabeliste.
 * @property totalCents Summe der Treffer in Cent (mit Vorzeichen, Ausgaben also negativ).
 */
data class SearchResult(
    val transactions: List<Transaction>,
    val totalCents: Long,
) {
    /** Anzahl der Treffer. */
    val count: Int get() = transactions.size
}

/**
 * Wendet [filter] auf [transactions] an und liefert Treffer, Summe und Anzahl.
 *
 * Reine Funktion: Sie verändert nichts und liefert für gleiche Eingaben immer dasselbe Ergebnis.
 * Ein Umsatz ist ein Treffer, wenn er **alle** gesetzten Kriterien des Filters erfüllt
 * (Bedeutung der einzelnen Felder siehe [SearchFilter]).
 *
 * Bei leerem Ergebnis ist die Summe 0.
 */
fun applyFilter(filter: SearchFilter, transactions: List<Transaction>): SearchResult {
    val hits = transactions.filter { transaction -> filter.matches(transaction) }
    return SearchResult(transactions = hits, totalCents = hits.sumOf { it.amountCents })
}

/**
 * Prüft, ob [transaction] alle gesetzten Kriterien dieses Filters erfüllt.
 * Jede Hilfsfunktion liefert `true`, wenn ihr Kriterium nicht gesetzt ist.
 */
private fun SearchFilter.matches(transaction: Transaction): Boolean =
    matchesCategory(transaction) &&
        matchesCounterparty(transaction) &&
        matchesDate(transaction) &&
        matchesAmount(transaction) &&
        matchesDirection(transaction) &&
        matchesKeywords(transaction)

/** Leere Menge = alle Kategorien erlaubt. */
private fun SearchFilter.matchesCategory(transaction: Transaction): Boolean =
    categories.isEmpty() || transaction.category in categories

/** Teilstring im Empfänger, Groß-/Kleinschreibung egal. */
private fun SearchFilter.matchesCounterparty(transaction: Transaction): Boolean =
    counterparty == null || transaction.counterparty.contains(counterparty, ignoreCase = true)

/** Beide Grenzen inklusive; eine fehlende Grenze schränkt nicht ein. */
private fun SearchFilter.matchesDate(transaction: Transaction): Boolean =
    (dateFrom == null || transaction.date >= dateFrom) &&
        (dateTo == null || transaction.date <= dateTo)

/** Vergleich mit dem Betrag ohne Vorzeichen, beide Grenzen inklusive. */
private fun SearchFilter.matchesAmount(transaction: Transaction): Boolean {
    val amount = abs(transaction.amountCents)
    return (minAmountCents == null || amount >= minAmountCents) &&
        (maxAmountCents == null || amount <= maxAmountCents)
}

/** Ein Betrag von genau 0 ist weder Ausgabe noch Eingang und passt nur zu [Direction.ANY]. */
private fun SearchFilter.matchesDirection(transaction: Transaction): Boolean =
    when (direction) {
        Direction.EXPENSE -> transaction.amountCents < 0
        Direction.INCOME -> transaction.amountCents > 0
        Direction.ANY -> true
    }

/** Jedes Stichwort muss in Empfänger, Verwendungszweck oder Kategoriename vorkommen. */
private fun SearchFilter.matchesKeywords(transaction: Transaction): Boolean {
    // all {} ist bei einer leeren Liste true: keine Stichwörter = keine Einschränkung.
    val searchableTexts = listOf(transaction.counterparty, transaction.purpose, transaction.category.label)
    return keywords.all { keyword ->
        searchableTexts.any { text -> text.contains(keyword, ignoreCase = true) }
    }
}
