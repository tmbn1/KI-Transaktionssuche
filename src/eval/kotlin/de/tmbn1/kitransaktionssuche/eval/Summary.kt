package de.tmbn1.kitransaktionssuche.eval

import kotlin.time.Duration

/**
 * Kennzahlen einer Messung. Quoten sind Anteile zwischen 0 und 1.
 *
 * @property fallbackRate Anteil der Fragen mit erwartetem Filter, bei denen die Stichwortsuche
 *   antworten musste. Unsinn-Fragen zählen nicht mit, dort ist der Fallback ja erwünscht.
 * @property fieldAccuracy Genauigkeit je Feld über alle Fragen, bei denen die KI einen Filter
 *   geliefert hat, der mit einem erwarteten verglichen wurde ([fieldComparisons] Stück).
 */
data class Summary(
    val questionCount: Int,
    val correctCount: Int,
    val exactCount: Int,
    val fallbackRate: Rate,
    val medianDuration: Duration,
    val fieldComparisons: Int,
    val fieldAccuracy: Map<FilterField, Rate>,
    val correctByKind: Map<QuestionKind, Rate>,
) {
    val correctRate: Rate get() = Rate(correctCount, questionCount)
    val exactRate: Rate get() = Rate(exactCount, questionCount)
}

/** Ein Anteil „[hits] von [total]“. Bei [total] = 0 ist der Anteil 0. */
data class Rate(val hits: Int, val total: Int) {
    val fraction: Double get() = if (total == 0) 0.0 else hits.toDouble() / total
}

/** Fasst die Bewertungen einer Messung zu Kennzahlen zusammen. */
fun summarize(results: List<QuestionResult>): Summary {
    val withExpectation = results.filter { it.question.expected != null }
    // mapNotNull überspringt die Fragen ohne Feldvergleich (wrongFields == null).
    val comparedFields: List<Set<FilterField>> = results.mapNotNull { it.wrongFields }

    return Summary(
        questionCount = results.size,
        correctCount = results.count { it.resultCorrect },
        exactCount = results.count { it.exactMatch },
        fallbackRate = Rate(withExpectation.count { it.usedFallback }, withExpectation.size),
        medianDuration = median(results.map { it.duration }),
        fieldComparisons = comparedFields.size,
        // associateWith baut eine Map: jedes Feld -> Anteil der Vergleiche, in denen es stimmte.
        fieldAccuracy = FilterField.entries.associateWith { field ->
            Rate(comparedFields.count { field !in it }, comparedFields.size)
        },
        // groupBy teilt die Ergebnisse nach Art auf; mapValues rechnet je Gruppe die Quote aus.
        correctByKind = results.groupBy { it.question.kind }
            .mapValues { (_, group) -> Rate(group.count { it.resultCorrect }, group.size) },
    )
}

/** Median; bei gerader Anzahl der Mittelwert der beiden mittleren Werte, bei leerer Liste 0. */
fun median(values: List<Duration>): Duration {
    if (values.isEmpty()) return Duration.ZERO
    val sorted = values.sorted()
    val middle = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
}
