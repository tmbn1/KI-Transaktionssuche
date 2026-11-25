package de.tmbn1.kitransaktionssuche

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import de.tmbn1.kitransaktionssuche.ai.OllamaConfig
import de.tmbn1.kitransaktionssuche.ai.OllamaQueryParser
import de.tmbn1.kitransaktionssuche.ai.SmartSearch
import de.tmbn1.kitransaktionssuche.ai.createOllamaHttpClient
import de.tmbn1.kitransaktionssuche.data.TransactionGenerator
import de.tmbn1.kitransaktionssuche.ui.SearchScreen
import de.tmbn1.kitransaktionssuche.ui.SearchStateHolder
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

private fun today(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

fun main() = application {
    // Ein HttpClient für die ganze Laufzeit; DisposableEffect schließt ihn, wenn die App endet.
    val httpClient = remember { createOllamaHttpClient() }
    DisposableEffect(httpClient) {
        onDispose { httpClient.close() }
    }

    // Die Suchen laufen in diesem Scope; er endet mit der App und bricht laufende Suchen ab.
    val scope = rememberCoroutineScope()

    // remember, damit Testdaten und State-Holder nur einmal erzeugt werden und nicht bei jedem Neuzeichnen.
    val stateHolder = remember {
        val parser = OllamaQueryParser(httpClient, OllamaConfig.fromEnvironment())
        SearchStateHolder(
            transactions = TransactionGenerator().generate(endDate = today()),
            smartSearch = SmartSearch(parser),
            scope = scope,
            today = ::today,
        )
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
