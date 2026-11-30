package de.tmbn1.kitransaktionssuche.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Farben der App an einer Stelle, damit der Kontrast-Test genau die Farben prüft, die angezeigt werden.
 * Eigene Farben statt Sparkassen-Rot, siehe Fahrplan.
 */
val AppColorScheme: ColorScheme = lightColorScheme()

/** Dunkles Rot für Ausgaben. Zusätzlich zeigt das Minuszeichen die Ausgabe an, nicht nur die Farbe. */
val ExpenseColor = Color(0xFFB3261E)

/** Kräftiges Blau für den Fokusrahmen; hebt sich vom Lila der Knöpfe und vom weißen Hintergrund ab. */
val FocusRingColor = Color(0xFF0B57D0)

/**
 * Deutlich sichtbarer Rahmen, solange dieses Element (oder ein Kind) den Tastaturfokus hat.
 *
 * Der Platz für Rahmen und Abstand ist immer reserviert, damit beim Fokuswechsel nichts springt.
 * Der Abstand trennt den Rahmen vom Element, so bleibt er auch an farbigen Knöpfen sichtbar.
 *
 * `composed { }` erlaubt in einem Modifier Compose-Funktionen wie `remember`: Jedes Element, das
 * den Modifier bekommt, erhält seinen eigenen Zustand `focused`.
 */
fun Modifier.focusRing(shape: Shape = RoundedCornerShape(8.dp)): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        // hasFocus: auch true, wenn ein Kind fokussiert ist (z. B. der eigentliche Knopf in Button).
        .onFocusChanged { focused = it.hasFocus }
        .border(width = 2.dp, color = if (focused) FocusRingColor else Color.Transparent, shape = shape)
        .padding(3.dp)
}
