package de.tmbn1.kitransaktionssuche.search

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Erster und letzter Tag des letzten Vorkommens von [month] bis [today]: dieses Jahr oder,
 * falls der Monat noch nicht erreicht ist, das Vorjahr.
 *
 * Gemeinsame Regel für den Prompt (Beispiele für das Sprachmodell) und die Stichwortsuche.
 */
fun lastOccurrence(month: Month, today: LocalDate): Pair<LocalDate, LocalDate> {
    val year = if (month <= today.month) today.year else today.year - 1
    val first = LocalDate(year, month, 1)
    return Pair(first, first.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)))
}

/** Deutscher Name des Monats, z. B. „März“. */
fun Month.germanName(): String = when (this) {
    Month.JANUARY -> "Januar"
    Month.FEBRUARY -> "Februar"
    Month.MARCH -> "März"
    Month.APRIL -> "April"
    Month.MAY -> "Mai"
    Month.JUNE -> "Juni"
    Month.JULY -> "Juli"
    Month.AUGUST -> "August"
    Month.SEPTEMBER -> "September"
    Month.OCTOBER -> "Oktober"
    Month.NOVEMBER -> "November"
    Month.DECEMBER -> "Dezember"
}

/**
 * Kleingeschriebener Monatsname -> Monat, z. B. "märz" -> MARCH. Dazu „maerz“ für Tastaturen ohne Umlaute.
 *
 * `associateBy` baut aus der Liste aller Monate eine Map; der Schlüssel ist, was im Lambda steht.
 */
val GERMAN_MONTHS: Map<String, Month> =
    Month.entries.associateBy { it.germanName().lowercase() } + ("maerz" to Month.MARCH)
