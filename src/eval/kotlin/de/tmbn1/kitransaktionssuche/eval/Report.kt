package de.tmbn1.kitransaktionssuche.eval

import de.tmbn1.kitransaktionssuche.ai.FilterSource
import de.tmbn1.kitransaktionssuche.search.Aggregation
import de.tmbn1.kitransaktionssuche.search.Direction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import de.tmbn1.kitransaktionssuche.ui.formatEuro
import java.util.Locale
import kotlin.time.Duration
import kotlin.time.DurationUnit

/** Was gemessen wurde; steht als Überschrift über dem Bericht. */
data class RunInfo(
    val promptName: String,
    val model: String,
    val splitName: String,
    val date: String,
)

/** Erzeugt den Bericht einer Messung als Markdown. */
fun renderReport(info: RunInfo, results: List<QuestionResult>): String {
    val summary = summarize(results)
    // buildString sammelt Text in einem StringBuilder; appendLine hängt eine Zeile an.
    return buildString {
        appendLine("# Evaluation: Prompt ${info.promptName}, ${info.model}, ${info.splitName}")
        appendLine()
        appendLine("Gemessen am ${info.date} mit ${summary.questionCount} Fragen.")
        appendLine()
        appendLine(summaryTableHeader())
        appendLine(summaryTableRow("Prompt ${info.promptName}, ${info.model}", summary))
        appendLine()

        appendLine("## Ergebnis korrekt je Art")
        appendLine()
        appendLine("| Art | Ergebnis korrekt |")
        appendLine("| --- | --- |")
        for ((kind, rate) in summary.correctByKind.toSortedMap()) {
            appendLine("| ${kind.label} | ${rate.format()} |")
        }
        appendLine()

        appendLine("## Genauigkeit je Feld")
        appendLine()
        appendLine("Nur Fragen, bei denen die KI einen Filter geliefert hat (${summary.fieldComparisons}).")
        appendLine()
        appendLine("| Feld | Genauigkeit |")
        appendLine("| --- | --- |")
        for ((field, rate) in summary.fieldAccuracy) {
            appendLine("| ${field.label} | ${rate.format()} |")
        }
        appendLine()

        appendLine("## Alle Fragen")
        appendLine()
        appendLine("| ID | Frage | korrekt | exakt | Quelle | Zeit | falsche Felder |")
        appendLine("| --- | --- | --- | --- | --- | --- | --- |")
        for (result in results) {
            val fields = result.wrongFields?.joinToString { it.label }?.ifEmpty { "–" } ?: "–"
            appendLine(
                "| ${result.question.id} | ${result.question.question.escape()} | ${result.resultCorrect.mark()} " +
                    "| ${result.exactMatch.mark()} | ${result.interpretation.source.label()} " +
                    "| ${result.duration.formatSeconds()} | $fields |",
            )
        }
        appendLine()

        val failures = results.filterNot { it.resultCorrect && it.exactMatch }
        appendLine("## Abweichungen (${failures.size})")
        for (result in failures) {
            appendLine()
            appendLine("**${result.question.id}**: ${result.question.question.escape()}")
            appendLine()
            appendLine("- erwartet: ${result.question.expectedFilter?.describe() ?: "kein KI-Filter (Unsinn)"}")
            appendLine("- erhalten (${result.interpretation.source.label()}): ${result.interpretation.filter.describe()}")
            for (notice in result.interpretation.notices) {
                appendLine("- Hinweis: $notice")
            }
        }
    }
}

/** Kopfzeile der Vergleichstabelle aus dem Fahrplan. */
fun summaryTableHeader(): String =
    "| Variante | Ergebnis korrekt | Exakter Treffer | Fallback-Quote | Antwortzeit (Median) |\n" +
        "| --- | --- | --- | --- | --- |"

/** Eine Zeile der Vergleichstabelle. */
fun summaryTableRow(variant: String, summary: Summary): String =
    "| $variant | ${summary.correctRate.format()} | ${summary.exactRate.format()} " +
        "| ${summary.fallbackRate.format()} | ${summary.medianDuration.formatSeconds()} |"

/** Kurze, lesbare Beschreibung eines Filters, nur mit den gesetzten Feldern. */
fun SearchFilter.describe(): String {
    val parts = buildList {
        if (categories.isNotEmpty()) add("Kategorien ${categories.sorted().joinToString("/")}")
        counterparty?.let { add("Empfänger „$it“") }
        if (dateFrom != null || dateTo != null) add("Zeitraum ${dateFrom ?: "…"} bis ${dateTo ?: "…"}")
        minAmountCents?.let { add("ab ${it.formatEuro()}") }
        maxAmountCents?.let { add("bis ${it.formatEuro()}") }
        if (direction != Direction.ANY) add(direction.name)
        if (aggregation != Aggregation.LIST) add(aggregation.name)
        if (keywords.isNotEmpty()) add("Stichwörter ${keywords.joinToString(", ")}")
    }
    return parts.joinToString(", ").ifEmpty { "(leer)" }
}

/** „70 % (23/33)“ */
fun Rate.format(): String = String.format(Locale.GERMANY, "%.0f %% (%d/%d)", fraction * 100, hits, total)

/** „2,3 s“ */
fun Duration.formatSeconds(): String = String.format(Locale.GERMANY, "%.1f s", toDouble(DurationUnit.SECONDS))

private fun Boolean.mark(): String = if (this) "ja" else "**nein**"

private fun FilterSource.label(): String = when (this) {
    FilterSource.AI -> "KI"
    FilterSource.KEYWORD -> "Stichwort"
    FilterSource.NONE -> "keine"
}

/** Ein senkrechter Strich würde die Markdown-Tabelle zerschneiden. */
private fun String.escape(): String = replace("|", "\\|")
