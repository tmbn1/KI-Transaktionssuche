package de.tmbn1.kitransaktionssuche.search

/**
 * Einfache Stichwortsuche: macht aus einem Suchtext einen [SearchFilter] mit [SearchFilter.keywords].
 *
 * Dient als Fallback, wenn das Sprachmodell fehlt oder einen ungültigen Filter liefert.
 * Die eigentliche Suche nach den Stichwörtern (in Empfänger, Verwendungszweck und Kategorie)
 * erledigt [applyFilter].
 */
class KeywordQueryParser {

    /**
     * Zerlegt [query] in Stichwörter:
     * 1. alles kleinschreiben,
     * 2. an allem trennen, was kein Buchstabe und keine Ziffer ist (Leerzeichen, Satzzeichen),
     * 3. leere Teile und Füllwörter aus [STOP_WORDS] entfernen,
     * 4. doppelte Stichwörter nur einmal behalten.
     *
     * Ein leerer Suchtext (oder einer aus lauter Füllwörtern) ergibt `SearchFilter()`,
     * also einen Filter, der auf alle Umsätze zutrifft.
     */
    fun parse(query: String): SearchFilter {
        val keywords = query
            .lowercase()
            .split(SEPARATOR)
            // split erzeugt einen leeren Teil, wenn der Text mit einem Trennzeichen beginnt oder endet (z. B. "?")
            .filter { word -> word.isNotBlank() && word !in STOP_WORDS }
            .distinct()
        return SearchFilter(keywords = keywords)
    }

    companion object {
        /** Trennt an jeder Folge von Zeichen, die weder Buchstabe noch Ziffer sind. */
        val SEPARATOR = Regex("[^\\p{L}\\p{N}]+")

        /** Füllwörter, die bei der Stichwortsuche ignoriert werden (kleingeschrieben). */
        val STOP_WORDS: Set<String> = setOf(
            "was", "wie", "wo", "wann", "wer", "welche", "welcher", "welches", "viel", "viele", "oft",
            "ich", "mir", "mich", "mein", "meine", "meinen", "habe", "hab", "hatte", "bin", "war",
            "der", "die", "das", "den", "dem", "des", "ein", "eine", "einen", "einem", "einer",
            "und", "oder", "für", "fürs", "im", "in", "am", "an", "bei", "beim", "von", "vom",
            "zu", "zum", "zur", "mit", "auf", "aus", "nach", "über", "unter", "alle", "allen", "alles",
            "zeig", "zeige", "mal", "bitte", "ausgegeben", "bezahlt", "gezahlt", "es", "gab", "gibt",
        )
    }
}
