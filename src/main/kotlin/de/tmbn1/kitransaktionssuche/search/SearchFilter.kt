package de.tmbn1.kitransaktionssuche.search

import de.tmbn1.kitransaktionssuche.domain.Category
import kotlinx.datetime.LocalDate

/**
 * Beschreibt, welche Umsätze gesucht werden.
 *
 * Jedes Feld ist ein eigenes Kriterium; ein Umsatz ist nur dann ein Treffer, wenn er alle
 * gesetzten Kriterien erfüllt. "Nicht gesetzt" heißt: `null`, leere Menge/Liste bzw. [Direction.ANY].
 * Ein Filter mit lauter Standardwerten (`SearchFilter()`) trifft daher auf alle Umsätze zu.
 *
 * @property categories Erlaubte Kategorien; leer = alle Kategorien.
 * @property counterparty Teil des Empfängernamens, Groß-/Kleinschreibung egal;
 *   `null` = jeder Empfänger.
 * @property dateFrom Frühestes Datum, inklusive; `null` = keine untere Grenze.
 * @property dateTo Spätestes Datum, inklusive; `null` = keine obere Grenze.
 * @property minAmountCents Mindestbetrag in Cent, inklusive, verglichen mit dem Betrag
 *   ohne Vorzeichen (eine Ausgabe von −120 € zählt als 120 €); `null` = keine Grenze.
 * @property maxAmountCents Höchstbetrag in Cent, inklusive, ebenfalls ohne Vorzeichen.
 * @property direction Nur Ausgaben, nur Eingänge oder beides.
 * @property aggregation Was die Frage wissen will (Liste, Summe, Anzahl). Beeinflusst nicht,
 *   welche Umsätze gefunden werden, sondern nur, was die Oberfläche hervorhebt.
 * @property keywords Stichwörter der Stichwortsuche (kleingeschrieben). Jedes muss in Empfänger,
 *   Verwendungszweck oder Kategoriename vorkommen. Wird nie vom Sprachmodell gesetzt.
 */
data class SearchFilter(
    val categories: Set<Category> = emptySet(),
    val counterparty: String? = null,
    val dateFrom: LocalDate? = null,
    val dateTo: LocalDate? = null,
    val minAmountCents: Long? = null,
    val maxAmountCents: Long? = null,
    val direction: Direction = Direction.ANY,
    val aggregation: Aggregation = Aggregation.LIST,
    val keywords: List<String> = emptyList(),
)

/** Richtung des Geldflusses. Die Namen entsprechen den Werten im JSON-Schema. */
enum class Direction {
    /** Nur Ausgaben (negativer Betrag). */
    EXPENSE,

    /** Nur Eingänge (positiver Betrag). */
    INCOME,

    /** Beides. */
    ANY,
}

/** Was der Nutzer wissen will. Die Namen entsprechen den Werten im JSON-Schema. */
enum class Aggregation {
    LIST,
    SUM,
    COUNT,
}
