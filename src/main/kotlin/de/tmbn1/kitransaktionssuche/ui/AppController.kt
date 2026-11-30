package de.tmbn1.kitransaktionssuche.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/**
 * Was im ganzen Fenster gilt: Tastenkürzel und Schriftgröße.
 *
 * Die Kürzel hängen am Fenster (`Window(onPreviewKeyEvent = …)`), nicht an einem Element.
 * So funktionieren sie auch, wenn gerade kein Element den Fokus hat.
 */
class AppController {

    /**
     * Verbindung zum Suchfeld: Das Suchfeld meldet sich mit `Modifier.focusRequester(searchFocus)` an,
     * danach setzt `searchFocus.requestFocus()` den Fokus dorthin.
     */
    val searchFocus = FocusRequester()

    /**
     * Faktor für die Schriftgröße. `mutableFloatStateOf` ist beobachtbarer Zustand: Ändert er sich,
     * zeichnet Compose alles neu, was ihn liest – auch außerhalb einer @Composable-Funktion angelegt.
     */
    var textZoom by mutableFloatStateOf(TextZoom.DEFAULT)
        private set

    fun zoomIn() {
        textZoom = TextZoom.larger(textZoom)
    }

    fun zoomOut() {
        textZoom = TextZoom.smaller(textZoom)
    }

    fun resetZoom() {
        textZoom = TextZoom.DEFAULT
    }

    /**
     * Fensterweite Kürzel; liefert `true`, wenn die Taste verarbeitet wurde.
     * - Strg+F (macOS: Cmd+F): Fokus ins Suchfeld
     * - Strg+Plus / Strg+Minus / Strg+0: Schrift größer, kleiner, Standard
     *
     * Strg und Cmd werden beide akzeptiert; unter Windows ist Meta die Windows-Taste, deren Kürzel
     * das System selbst abfängt, es gibt also keinen Konflikt.
     */
    fun handleShortcut(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        if (!event.isCtrlPressed && !event.isMetaPressed) return false
        when (event.key) {
            Key.F -> searchFocus.requestFocus()
            // Plus: deutsche Tastatur, Equals: US-Tastatur (dort liegt + auf derselben Taste)
            Key.Plus, Key.Equals, Key.NumPadAdd -> zoomIn()
            Key.Minus, Key.NumPadSubtract -> zoomOut()
            Key.Zero, Key.NumPad0 -> resetZoom()
            else -> return false
        }
        return true
    }
}
