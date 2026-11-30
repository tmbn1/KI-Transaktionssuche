package de.tmbn1.kitransaktionssuche.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.domain.Transaction
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccessibilityTest {

    // Screenreader-Text

    @Test
    fun `Ausgabe wird als ein Satz mit ausgeschriebenem Monat und minus vorgelesen`() {
        val transaction = Transaction(1, LocalDate(2026, 10, 12), -2_340, "Frischmarkt Nord", "Kartenzahlung", Category.LEBENSMITTEL)

        assertEquals("12. Oktober 2026, Frischmarkt Nord, Lebensmittel, minus 23,40 Euro", spokenDescription(transaction))
    }

    @Test
    fun `Eingang mit plus, Tausenderpunkt und Umlaut im Monat`() {
        val transaction = Transaction(2, LocalDate(2026, 3, 1), 285_000, "Musterfirma Beispiel GmbH", "Gehalt", Category.GEHALT)

        assertEquals("1. März 2026, Musterfirma Beispiel GmbH, Gehalt, plus 2.850,00 Euro", spokenDescription(transaction))
    }

    @Test
    fun `Betraege ohne Euro-Zeichen und mit Vorzeichen als Wort`() {
        assertEquals("minus 0,05 Euro", spokenAmount(-5))
        assertEquals("plus 1.234.567,89 Euro", spokenAmount(123_456_789))
        assertEquals("0,00 Euro", spokenAmount(0))
    }

    // Kontrast

    @Test
    fun `Kontrast - bekannte Werte der WCAG-Formel`() {
        assertEquals(21.0, contrastRatio(Color.Black, Color.White), 0.01)
        assertEquals(1.0, contrastRatio(Color.Red, Color.Red), 0.001)
        // Reihenfolge egal
        assertEquals(contrastRatio(ExpenseColor, Color.White), contrastRatio(Color.White, ExpenseColor), 0.0001)
        // Bekannter Grenzfall: #767676 auf Weiß ist knapp über 4,5.
        assertEquals(4.54, contrastRatio(Color(0xFF767676), Color.White), 0.01)
    }

    @Test
    fun `alle Textfarben der App erreichen mindestens 4,5 zu 1`() {
        val scheme = AppColorScheme
        val textPairs = mapOf(
            "Text auf Hintergrund" to (scheme.onSurface to scheme.surface),
            "Nebentext (Demo-Hinweis, Zweck, Chips)" to (scheme.onSurfaceVariant to scheme.surface),
            "Ausgaben-Rot" to (ExpenseColor to scheme.surface),
            "Hinweiskasten" to (scheme.onSecondaryContainer to scheme.secondaryContainer),
            "Suchen-Knopf" to (scheme.onPrimary to scheme.primary),
            "Fehlermeldung im Textfeld" to (scheme.error to scheme.surface),
        )

        for ((name, colors) in textPairs) {
            val ratio = contrastRatio(colors.first, colors.second)
            assertTrue(ratio >= 4.5, "$name: ${"%.2f".format(ratio)}")
        }
    }

    @Test
    fun `Fokusrahmen hebt sich mit mindestens 3 zu 1 ab, auch vom Knopf`() {
        // WCAG verlangt für Bedienelemente und Fokusanzeigen 3 : 1 zur Umgebung.
        assertTrue(contrastRatio(FocusRingColor, AppColorScheme.surface) >= 3.0)
        // Zwischen Rahmen und Knopf liegt ein Abstand; trotzdem soll der Rahmen nicht wie der Knopf aussehen.
        assertTrue(FocusRingColor != AppColorScheme.primary)
    }

    // Schmales Fenster

    @Test
    fun `kompaktes Layout bei schmalem Fenster, Grenze waechst mit der Schrift`() {
        assertTrue(isCompactWidth(400.dp, fontScale = 1.0f))
        assertFalse(isCompactWidth(800.dp, fontScale = 1.0f))
        // Gleiche Breite, doppelte Schrift: Nebeneinander passt es nicht mehr.
        assertTrue(isCompactWidth(800.dp, fontScale = 2.0f))
    }

    // Text-Zoom

    @Test
    fun `Text-Zoom springt zwischen festen Stufen und bleibt an den Enden stehen`() {
        assertEquals(1.15f, TextZoom.larger(1.0f))
        assertEquals(0.85f, TextZoom.smaller(1.0f))
        assertEquals(2.0f, TextZoom.larger(2.0f))
        assertEquals(0.85f, TextZoom.smaller(0.85f))
        // Auch krumme Werte landen auf der nächsten Stufe.
        assertEquals(1.3f, TextZoom.larger(1.2f))
        assertEquals(1.15f, TextZoom.smaller(1.2f))
    }

    @Test
    fun `einmal hoch und wieder runter ergibt den Ausgangswert`() {
        for (step in TextZoom.STEPS.dropLast(1)) {
            assertEquals(step, TextZoom.smaller(TextZoom.larger(step)))
        }
    }
}
