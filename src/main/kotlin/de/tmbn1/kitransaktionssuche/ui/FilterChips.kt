package de.tmbn1.kitransaktionssuche.ui

import de.tmbn1.kitransaktionssuche.search.Direction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.datetime.LocalDate
import kotlinx.datetime.format
import kotlinx.datetime.format.char

/**
 * Ein Kriterium des aktiven Filters, angezeigt als Chip unter dem Suchfeld.
 *
 * @property label Anzeigetext, z. B. „Lebensmittel“ oder „01.10.–31.10.2026“.
 * @property remove Funktion, die aus einem Filter den Filter ohne dieses Kriterium macht.
 *   Eine Funktion als Wert: Jeder Chip weiß selbst, wie er sich entfernt.
 */
class FilterChip(
    val label: String,
    val remove: (SearchFilter) -> SearchFilter,
)

/**
 * Zerlegt [filter] in einzeln entfernbare Chips, damit der Nutzer sieht, was die Suche verstanden hat.
 * Die Auswertungsart (Liste/Summe/Anzahl) ist kein Chip, sie zeigt sich in der Ergebniszeile.
 */
fun filterChips(filter: SearchFilter): List<FilterChip> = buildList {
    for (category in filter.categories.sortedBy { it.ordinal }) {
        add(FilterChip(category.label) { it.copy(categories = it.categories - category) })
    }
    filter.counterparty?.let { name ->
        add(FilterChip("Empfänger: $name") { it.copy(counterparty = null) })
    }
    dateRangeLabel(filter.dateFrom, filter.dateTo)?.let { label ->
        add(FilterChip(label) { it.copy(dateFrom = null, dateTo = null) })
    }
    amountRangeLabel(filter.minAmountCents, filter.maxAmountCents)?.let { label ->
        add(FilterChip(label) { it.copy(minAmountCents = null, maxAmountCents = null) })
    }
    when (filter.direction) {
        Direction.EXPENSE -> add(FilterChip("Nur Ausgaben") { it.copy(direction = Direction.ANY) })
        Direction.INCOME -> add(FilterChip("Nur Eingänge") { it.copy(direction = Direction.ANY) })
        Direction.ANY -> Unit
    }
    for (keyword in filter.keywords) {
        add(FilterChip("„$keyword“") { it.copy(keywords = it.keywords - keyword) })
    }
}

private val DAY_MONTH = LocalDate.Format {
    day()
    char('.')
    monthNumber()
    char('.')
}

/** z. B. „01.10.–31.10.2026“, „ab 01.10.2026“, „bis 31.10.2026“; `null` ohne Grenzen. */
internal fun dateRangeLabel(from: LocalDate?, to: LocalDate?): String? = when {
    // Nach der Prüfung auf != null behandelt Kotlin from und to im Zweig als nicht-null (Smart Cast).
    from != null && to != null -> when {
        from == to -> from.formatGerman()
        // Gleiches Jahr: Jahr nur einmal am Ende.
        from.year == to.year -> "${from.format(DAY_MONTH)}–${to.formatGerman()}"
        else -> "${from.formatGerman()}–${to.formatGerman()}"
    }
    from != null -> "ab ${from.formatGerman()}"
    to != null -> "bis ${to.formatGerman()}"
    else -> null
}

/** z. B. „50,00 € bis 100,00 €“, „ab 50,00 €“, „bis 100,00 €“; `null` ohne Grenzen. */
internal fun amountRangeLabel(minCents: Long?, maxCents: Long?): String? = when {
    minCents != null && maxCents != null -> "${minCents.formatEuro()} bis ${maxCents.formatEuro()}"
    minCents != null -> "ab ${minCents.formatEuro()}"
    maxCents != null -> "bis ${maxCents.formatEuro()}"
    else -> null
}
