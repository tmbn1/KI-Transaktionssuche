package de.tmbn1.kitransaktionssuche

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import de.tmbn1.kitransaktionssuche.data.TransactionGenerator
import de.tmbn1.kitransaktionssuche.ui.SearchScreen
import de.tmbn1.kitransaktionssuche.ui.SearchStateHolder
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

fun main() = application {
    // remember, damit die Testdaten nur einmal erzeugt werden und nicht bei jedem Neuzeichnen.
    val stateHolder = remember {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        SearchStateHolder(TransactionGenerator().generate(endDate = today))
    }

    Window(
        onCloseRequest = ::exitApplication,
        title = "KI-Transaktionssuche",
    ) {
        MaterialTheme {
            Surface(modifier = Modifier.fillMaxSize()) {
                SearchScreen(stateHolder)
            }
        }
    }
}
