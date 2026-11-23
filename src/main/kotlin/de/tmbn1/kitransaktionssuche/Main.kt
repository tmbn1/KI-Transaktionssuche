package de.tmbn1.kitransaktionssuche

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "KI-Transaktionssuche",
    ) {
        MaterialTheme {
            Surface(modifier = Modifier.fillMaxSize()) {
                Text("Projekt-Setup abgeschlossen")
            }
        }
    }
}
