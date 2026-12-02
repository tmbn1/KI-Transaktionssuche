package de.tmbn1.kitransaktionssuche.search

import de.tmbn1.kitransaktionssuche.domain.Category
import kotlinx.datetime.LocalDate

/**
 * Einfache Suche ohne Sprachmodell: macht aus einem Suchtext einen [SearchFilter].
 *
 * Dient als Fallback, wenn das Sprachmodell fehlt oder einen ungültigen Filter liefert.
 * Feste Regeln statt KI, also immer dasselbe Ergebnis für dieselbe Frage:
 * - Monatsname („Oktober“): Zeitraum, letztes Vorkommen bis heute
 * - Kategoriename („Lebensmittel“, auch „Restaurantbesuche“ oder „Versicherungen“): Kategorie
 * - „ausgegeben“, „Ausgaben“, „bezahlt“ …: nur Ausgaben; „Eingänge“, „Einnahmen“ …: nur Eingänge
 * - „wie viel“: Summe; „wie oft“, „wie viele“: Anzahl
 * - Füllwörter aus [STOP_WORDS] fallen weg
 * - alle übrigen Wörter werden Stichwörter, die in Empfänger, Verwendungszweck oder
 *   Kategoriename vorkommen müssen (das prüft [applyFilter])
 *
 * Ein leerer Suchtext (oder einer aus lauter Füllwörtern) ergibt `SearchFilter()`,
 * also einen Filter, der auf alle Umsätze zutrifft.
 */
class KeywordQueryParser {

    /** @param today Bezugsdatum für Monatsnamen: „Dezember“ meint im März den Dezember des Vorjahres. */
    fun parse(query: String, today: LocalDate): SearchFilter {
        val text = query.lowercase()
        val words = text
            .split(SEPARATOR)
            // split erzeugt einen leeren Teil, wenn der Text mit einem Trennzeichen beginnt oder endet (z. B. "?")
            .filter { it.isNotBlank() }
            .distinct()

        // partition teilt die Liste in zwei: Wörter, die eine Regel erkennt, und den Rest.
        val (recognized, rest) = words.partition { word ->
            word in GERMAN_MONTHS || categoryFor(word) != null || word in EXPENSE_WORDS || word in INCOME_WORDS
        }
        val dateRange = monthRange(recognized.mapNotNull { GERMAN_MONTHS[it] }.map { lastOccurrence(it, today) }, today)

        return SearchFilter(
            categories = recognized.mapNotNull(::categoryFor).toSet(),
            dateFrom = dateRange?.first,
            dateTo = dateRange?.second,
            direction = when {
                recognized.any { it in EXPENSE_WORDS } -> Direction.EXPENSE
                recognized.any { it in INCOME_WORDS } -> Direction.INCOME
                else -> Direction.ANY
            },
            aggregation = when {
                // Zuerst COUNT: "wie viele" enthält "wie viel".
                COUNT_PHRASE.containsMatchIn(text) -> Aggregation.COUNT
                SUM_PHRASE.containsMatchIn(text) -> Aggregation.SUM
                else -> Aggregation.LIST
            },
            keywords = rest.filter { it !in STOP_WORDS },
        )
    }

    /**
     * Ein Zeitraum über alle genannten Monate, vom frühesten Anfang bis zum spätesten Ende,
     * höchstens bis heute; `null`, wenn kein Monat genannt ist.
     */
    private fun monthRange(months: List<Pair<LocalDate, LocalDate>>, today: LocalDate): Pair<LocalDate, LocalDate>? {
        if (months.isEmpty()) return null
        return Pair(months.minOf { it.first }, months.maxOf { it.second }.coerceAtMost(today))
    }

    /**
     * Die Kategorie zu einem Wort oder `null`. Passt, wenn das Wort mit dem Kategorienamen beginnt
     * („restaurantbesuche“, „versicherungen“) oder ein gekürzter Name ab 4 Buchstaben ist
     * („mobil“ ja, „abo“ nein: Das bleibt ein Stichwort und findet die Abos über den Verwendungszweck).
     */
    private fun categoryFor(word: String): Category? =
        CATEGORY_NAMES.entries.firstOrNull { (name, _) ->
            word.startsWith(name) || (word.length >= MIN_PREFIX && name.startsWith(word))
        }?.value

    companion object {
        /** Trennt an jeder Folge von Zeichen, die weder Buchstabe noch Ziffer sind. */
        val SEPARATOR = Regex("[^\\p{L}\\p{N}]+")

        /** „wie oft“, „wie viele“, auch zusammengeschrieben („wieviele“). `\b` ist eine Wortgrenze. */
        private val COUNT_PHRASE = Regex("\\bwie\\s*(oft|viele)\\b")

        /** „wie viel“, auch zusammengeschrieben („wieviel“). */
        private val SUM_PHRASE = Regex("\\bwie\\s*viel\\b")

        /** Gekürzte Kategorienamen zählen erst ab dieser Länge, damit kurze Wörter nicht zufällig passen. */
        private const val MIN_PREFIX = 4

        /**
         * Anzeigename und Enum-Name, kleingeschrieben, z. B. "mobilität" und "mobilitaet".
         * `associateBy` macht daraus eine Map Name -> Kategorie.
         */
        private val CATEGORY_NAMES: Map<String, Category> =
            Category.entries.associateBy { it.label.lowercase() } + Category.entries.associateBy { it.name.lowercase() }

        /** Wörter, die auf Ausgaben hinweisen. */
        val EXPENSE_WORDS: Set<String> = setOf("ausgegeben", "ausgaben", "ausgabe", "bezahlt", "gezahlt", "abbuchungen")

        /** Wörter, die auf Eingänge hinweisen. */
        val INCOME_WORDS: Set<String> = setOf("eingänge", "eingang", "einnahmen", "einnahme", "eingegangen")

        /** Füllwörter, die bei der Stichwortsuche ignoriert werden (kleingeschrieben). */
        val STOP_WORDS: Set<String> = setOf(
            "was", "wie", "wo", "wann", "wer", "welche", "welcher", "welches", "viel", "viele", "oft", "wieviel", "wieviele",
            "ich", "mir", "mich", "mein", "meine", "meinen", "habe", "hab", "hatte", "bin", "war",
            "der", "die", "das", "den", "dem", "des", "ein", "eine", "einen", "einem", "einer",
            "und", "oder", "für", "fürs", "im", "in", "am", "an", "bei", "beim", "von", "vom",
            "zu", "zum", "zur", "mit", "auf", "aus", "nach", "über", "unter", "alle", "allen", "alles",
            "zeig", "zeige", "mal", "bitte", "es", "gab", "gibt", "insgesamt",
            "geld", "umsatz", "umsätze", "buchung", "buchungen",
        )
    }
}
