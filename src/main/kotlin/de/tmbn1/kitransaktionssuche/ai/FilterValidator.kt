package de.tmbn1.kitransaktionssuche.ai

import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.search.Aggregation
import de.tmbn1.kitransaktionssuche.search.Direction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.datetime.LocalDate
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.enums.enumEntries

/** Längster erlaubter Empfängername im Filter. */
const val MAX_COUNTERPARTY_LENGTH = 50

/** Beträge darüber gelten als unplausibel. */
const val MAX_AMOUNT_EURO = 1_000_000.0

/**
 * Prüft den Filter des Sprachmodells und wandelt ihn in einen [SearchFilter] um.
 *
 * Reine Funktion. Ungültige Teile werden verworfen statt die ganze Antwort abzulehnen;
 * jeder verworfene Teil erzeugt einen Hinweis in [ParsedQuery.notices]:
 * - Datum ungültig oder `dateFrom` nach `dateTo`: Zeitraum verwerfen.
 * - Zeitraum in der Zukunft: `dateTo` auf [today] begrenzen; beginnt er erst nach heute, verwerfen.
 * - Betrag negativ, über [MAX_AMOUNT_EURO] oder Minimum über Maximum: Betragsfilter verwerfen.
 * - Empfänger: Leerraum am Rand entfernen, auf [MAX_COUNTERPARTY_LENGTH] Zeichen kürzen.
 * - Unbekannte Kategorien werden ignoriert, unbekannte Richtung/Auswertung durch den Standard ersetzt.
 * - Euro werden erst nach der Prüfung in Cent umgerechnet.
 *
 * Ob der Filter danach leer ist, entscheidet der Aufrufer ([SmartSearch]).
 */
fun validateFilter(raw: ModelFilter, today: LocalDate): ParsedQuery {
    val notices = mutableListOf<String>()
    val dateRange = validateDateRange(raw.dateFrom, raw.dateTo, today, notices)
    val amountRange = validateAmountRange(raw.minAmountEuro, raw.maxAmountEuro, notices)

    val filter = SearchFilter(
        categories = raw.categories.mapNotNull { name -> enumByName<Category>(name) }.toSet(),
        counterparty = raw.counterparty?.trim()?.take(MAX_COUNTERPARTY_LENGTH)?.trim()?.ifEmpty { null },
        dateFrom = dateRange?.first,
        dateTo = dateRange?.second,
        minAmountCents = amountRange?.first,
        maxAmountCents = amountRange?.second,
        direction = enumByName<Direction>(raw.direction) ?: Direction.ANY,
        aggregation = enumByName<Aggregation>(raw.aggregation) ?: Aggregation.LIST,
    )
    return ParsedQuery(filter, notices)
}

/**
 * Liefert den geprüften Zeitraum als Paar (von, bis), wobei jede Seite `null` sein darf,
 * oder `null`, wenn der Zeitraum verworfen wird. Leere Strings gelten als „nicht gesetzt“.
 */
private fun validateDateRange(
    rawFrom: String?,
    rawTo: String?,
    today: LocalDate,
    notices: MutableList<String>,
): Pair<LocalDate?, LocalDate?>? {
    val from: LocalDate?
    val to: LocalDate?
    try {
        from = rawFrom?.trim()?.ifEmpty { null }?.let { LocalDate.parse(it) }
        to = rawTo?.trim()?.ifEmpty { null }?.let { LocalDate.parse(it) }
    } catch (e: IllegalArgumentException) {
        // LocalDate.parse wirft DateTimeFormatException, eine Unterklasse von IllegalArgumentException.
        notices += "Die KI hat ein ungültiges Datum geliefert, der Zeitraum wurde nicht berücksichtigt."
        return null
    }

    if (from != null && to != null && from > to) {
        notices += "Der erkannte Zeitraum endet vor seinem Beginn und wurde nicht berücksichtigt."
        return null
    }
    if (from != null && from > today) {
        notices += "Der erkannte Zeitraum liegt in der Zukunft und wurde nicht berücksichtigt."
        return null
    }
    // Endet der Zeitraum nach heute (z. B. „diesen Monat“), endet er eben heute.
    return Pair(from, to?.coerceAtMost(today))
}

/**
 * Liefert die geprüften Betragsgrenzen in Cent als Paar (min, max), jede Seite darf `null` sein,
 * oder `null`, wenn der Betragsfilter verworfen wird.
 */
private fun validateAmountRange(minEuro: Double?, maxEuro: Double?, notices: MutableList<String>): Pair<Long?, Long?>? {
    val plausible = listOfNotNull(minEuro, maxEuro).all { it in 0.0..MAX_AMOUNT_EURO }
    if (!plausible) {
        notices += "Der erkannte Betrag ist unplausibel, der Betragsfilter wurde nicht berücksichtigt."
        return null
    }
    if (minEuro != null && maxEuro != null && minEuro > maxEuro) {
        notices += "Der Mindestbetrag liegt über dem Höchstbetrag, der Betragsfilter wurde nicht berücksichtigt."
        return null
    }
    return Pair(minEuro?.let(::euroToCents), maxEuro?.let(::euroToCents))
}

/**
 * Euro in Cent, kaufmännisch gerundet: 12.345 -> 1235.
 * [BigDecimal.valueOf] nutzt die kürzeste Dezimaldarstellung des Doubles (0.1 bleibt 0.1),
 * dadurch entstehen keine Fehler wie 0.1 * 100 = 10.000000000000002.
 */
internal fun euroToCents(euro: Double): Long =
    BigDecimal.valueOf(euro).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()

/**
 * Sucht den Enum-Wert mit diesem Namen, unabhängig von Groß-/Kleinschreibung und Leerraum; sonst `null`.
 * `reified` macht den Typparameter [E] zur Laufzeit verfügbar, deshalb geht `enumEntries<E>()`.
 */
private inline fun <reified E : Enum<E>> enumByName(name: String): E? =
    enumEntries<E>().find { it.name.equals(name.trim(), ignoreCase = true) }
