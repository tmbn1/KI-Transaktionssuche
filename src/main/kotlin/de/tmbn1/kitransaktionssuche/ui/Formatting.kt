package de.tmbn1.kitransaktionssuche.ui

import kotlinx.datetime.LocalDate
import kotlinx.datetime.format
import kotlinx.datetime.format.char
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

/**
 * Formatiert einen Betrag in Cent als Euro-Betrag im deutschen Format, z. B. `-1.234,56 €`.
 *
 * Zwischen Zahl und € steht ein geschütztes Leerzeichen (`\u00A0`), damit beides nie
 * auf zwei Zeilen umbrochen wird. Der Umweg über [BigDecimal] statt Double vermeidet
 * Rundungsfehler auch bei sehr großen Beträgen.
 */
fun Long.formatEuro(): String {
    // NumberFormat ist nicht threadsicher, deshalb pro Aufruf eine eigene Instanz.
    val format = NumberFormat.getCurrencyInstance(Locale.GERMANY)
    // valueOf(cents, 2): Cent-Wert mit 2 Nachkommastellen, also 123456 -> 1234.56
    return format.format(BigDecimal.valueOf(this, 2))
}

private val GERMAN_DATE = LocalDate.Format {
    day()
    char('.')
    monthNumber()
    char('.')
    year()
}

/** Formatiert ein Datum als `TT.MM.JJJJ`, z. B. `05.10.2026`. */
fun LocalDate.formatGerman(): String = format(GERMAN_DATE)
