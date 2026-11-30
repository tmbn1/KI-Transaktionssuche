package de.tmbn1.kitransaktionssuche.ui

import androidx.compose.ui.graphics.Color
import de.tmbn1.kitransaktionssuche.domain.Transaction
import kotlinx.datetime.toJavaLocalDate
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** z. B. „12. Oktober 2026“ */
private val SPOKEN_DATE = DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMAN)

/**
 * Text, den der Screenreader für eine Umsatzzeile vorliest, z. B.
 * „12. Oktober 2026, Frischmarkt Nord, Lebensmittel, minus 23,40 Euro“.
 *
 * Ausgeschriebener Monat und „minus“/„plus“ statt „12.10.2026“ und „-23,40 €“, weil Screenreader
 * Abkürzungen und Zeichen sehr unterschiedlich vorlesen. Der Verwendungszweck fehlt bewusst,
 * damit die Zeile kurz bleibt.
 */
fun spokenDescription(transaction: Transaction): String {
    // toJavaLocalDate wandelt das kotlinx-Datum in ein java.time-Datum um, das deutsch formatieren kann.
    val date = transaction.date.toJavaLocalDate().format(SPOKEN_DATE)
    return "$date, ${transaction.counterparty}, ${transaction.category.label}, ${spokenAmount(transaction.amountCents)}"
}

/** „minus 23,40 Euro“, „plus 2.850,00 Euro“ oder „0,00 Euro“. */
fun spokenAmount(cents: Long): String {
    val format = NumberFormat.getNumberInstance(Locale.GERMANY).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    val number = format.format(BigDecimal.valueOf(abs(cents), 2))
    return when {
        cents < 0 -> "minus $number Euro"
        cents > 0 -> "plus $number Euro"
        else -> "$number Euro"
    }
}

/**
 * Kontrastverhältnis zweier Farben nach WCAG 2, von 1 (gleiche Farbe) bis 21 (Schwarz auf Weiß).
 * Normaler Text braucht mindestens 4,5, Bedienelemente wie ein Fokusrahmen mindestens 3.
 */
fun contrastRatio(foreground: Color, background: Color): Double {
    val a = relativeLuminance(foreground)
    val b = relativeLuminance(background)
    return (max(a, b) + 0.05) / (min(a, b) + 0.05)
}

/**
 * Wahrgenommene Helligkeit einer (deckenden) Farbe nach WCAG: Jeder Farbkanal wird von sRGB in
 * lineares Licht umgerechnet und dann gewichtet, weil das Auge Grün viel heller empfindet als Blau.
 */
private fun relativeLuminance(color: Color): Double {
    fun linear(channel: Float): Double {
        val c = channel.toDouble()
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
}

/**
 * Feste Stufen für die Schriftgröße der App (Strg+Plus/Minus).
 *
 * Nötig, weil Compose for Desktop die Textgröße des Betriebssystems nicht übernimmt
 * (in den Compose-Quellen ist `fontScale = 1f` fest eingetragen).
 */
object TextZoom {
    const val DEFAULT = 1.0f
    val STEPS = listOf(0.85f, 1.0f, 1.15f, 1.3f, 1.5f, 1.75f, 2.0f)

    /** Nächstgrößere Stufe; an der größten bleibt es. */
    fun larger(current: Float): Float = STEPS.firstOrNull { it > current + EPSILON } ?: STEPS.last()

    /** Nächstkleinere Stufe; an der kleinsten bleibt es. */
    fun smaller(current: Float): Float = STEPS.lastOrNull { it < current - EPSILON } ?: STEPS.first()

    /** Floats sind nicht exakt (1.15f ist intern 1.1499999…), deshalb mit kleiner Toleranz vergleichen. */
    private const val EPSILON = 0.001f
}
