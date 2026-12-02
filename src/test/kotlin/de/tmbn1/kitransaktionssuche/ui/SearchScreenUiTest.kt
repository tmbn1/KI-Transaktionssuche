package de.tmbn1.kitransaktionssuche.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import de.tmbn1.kitransaktionssuche.ai.FakeQueryParser
import de.tmbn1.kitransaktionssuche.ai.ParsedQuery
import de.tmbn1.kitransaktionssuche.ai.SmartSearch
import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.domain.Transaction
import de.tmbn1.kitransaktionssuche.search.Direction
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests der echten Oberfläche ohne sichtbares Fenster.
 *
 * `runComposeUiTest` zeichnet die Composables im Speicher. Gesucht wird über den Semantics-Baum,
 * also über dieselben Informationen, die auch ein Screenreader bekommt.
 */
@OptIn(ExperimentalTestApi::class)
class SearchScreenUiTest {

    private val transactions = listOf(
        Transaction(1, LocalDate(2026, 10, 1), 285_000, "Musterfirma Beispiel GmbH", "Gehalt Oktober 2026", Category.GEHALT),
        Transaction(2, LocalDate(2026, 11, 2), -6_150, "Frischmarkt Nord", "Kartenzahlung", Category.LEBENSMITTEL),
    )

    // Neueste zuerst: Frischmarkt oben, Gehalt darunter.
    private val foodRow = "2. November 2026, Frischmarkt Nord, Lebensmittel, minus 61,50 Euro"
    private val salaryRow = "1. Oktober 2026, Musterfirma Beispiel GmbH, Gehalt, plus 2.850,00 Euro"

    private val foodFilter = SearchFilter(categories = setOf(Category.LEBENSMITTEL), direction = Direction.EXPENSE)

    private class App(val holder: SearchStateHolder, val controller: AppController)

    /** Startet die App wie in Main.kt, die Fenster-Tastenkürzel hängen an einer umschließenden Box. */
    private fun ComposeUiTest.startApp(
        answer: suspend (String) -> ParsedQuery = { ParsedQuery(foodFilter) },
    ): App {
        val controller = AppController()
        lateinit var holder: SearchStateHolder
        setContent {
            val scope = rememberCoroutineScope()
            holder = remember {
                SearchStateHolder(transactions, SmartSearch(FakeQueryParser(answer), onAiFailure = {}), scope) { LocalDate(2026, 11, 25) }
            }
            Box(Modifier.onPreviewKeyEvent(controller::handleShortcut)) {
                TransactionSearchApp(holder, controller)
            }
        }
        waitForIdle()
        return App(holder, controller)
    }

    private fun ComposeUiTest.searchField() = onNode(hasSetTextAction())

    private fun ComposeUiTest.searchFor(text: String) {
        searchField().performTextInput(text)
        searchField().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
    }

    @Test
    fun `jede Umsatzzeile ist ein einziges Element mit einem ganzen Satz`() = runComposeUiTest {
        startApp()

        onNodeWithContentDescription(foodRow).assertExists()
        onNodeWithContentDescription(salaryRow).assertExists()
        // Die Einzeltexte der Zeile tauchen nicht zusätzlich auf. Geprüft im normalen (zusammengeführten)
        // Baum: Den bekommt auch der Screenreader. Der „unmerged tree“ zeigt zum Debuggen alles.
        onAllNodesWithText("Frischmarkt Nord").assertCountEquals(0)
    }

    @Test
    fun `beim Start steht der Fokus im Suchfeld`() = runComposeUiTest {
        startApp()

        searchField().assertIsFocused()
    }

    @Test
    fun `Strg+F setzt den Fokus von ueberall ins Suchfeld`() = runComposeUiTest {
        startApp()
        onNodeWithContentDescription(salaryRow).requestFocus()

        onNodeWithContentDescription(salaryRow).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.F) } }

        searchField().assertIsFocused()
    }

    @Test
    fun `Pfeiltasten wechseln zwischen den Umsatzzeilen`() = runComposeUiTest {
        startApp()
        onNodeWithContentDescription(foodRow).requestFocus()

        onNodeWithContentDescription(foodRow).performKeyInput { pressKey(Key.DirectionDown) }
        onNodeWithContentDescription(salaryRow).assertIsFocused()

        onNodeWithContentDescription(salaryRow).performKeyInput { pressKey(Key.DirectionUp) }
        onNodeWithContentDescription(foodRow).assertIsFocused()
    }

    @Test
    fun `Esc in der Liste springt zurueck ins Suchfeld`() = runComposeUiTest {
        startApp()
        onNodeWithContentDescription(salaryRow).requestFocus()

        onNodeWithContentDescription(salaryRow).performKeyInput { pressKey(Key.Escape) }

        searchField().assertIsFocused()
    }

    @Test
    fun `Esc im Suchfeld leert es und zeigt wieder alle Umsaetze`() = runComposeUiTest {
        val app = startApp()
        searchFor("Lebensmittel")
        onNodeWithContentDescription(salaryRow).assertDoesNotExist()

        searchField().performKeyInput { pressKey(Key.Escape) }
        waitForIdle()

        assertEquals("", app.holder.state.value.query)
        onNodeWithContentDescription(salaryRow).assertExists()
    }

    @Test
    fun `Chip hat einen sprechenden Namen und Enter entfernt ihn`() = runComposeUiTest {
        startApp()
        searchFor("Lebensmittel")
        val chip = onNodeWithContentDescription("Filter Lebensmittel entfernen")
        // Das ✕ ist Deko und für den Screenreader unsichtbar.
        onAllNodesWithText("✕").assertCountEquals(0)

        chip.requestFocus()
        chip.performKeyInput { pressKey(Key.Enter) }
        waitForIdle()

        onNodeWithContentDescription("Filter Lebensmittel entfernen").assertDoesNotExist()
        onNodeWithContentDescription("Filter Nur Ausgaben entfernen").assertExists()
        searchField().assertIsFocused()
    }

    @Test
    fun `waehrend einer Suche sind die Chips gesperrt`() = runComposeUiTest {
        val secondAnswer = CompletableDeferred<ParsedQuery>()
        var calls = 0
        startApp { if (calls++ == 0) ParsedQuery(foodFilter) else secondAnswer.await() }
        searchFor("Lebensmittel")
        val chip = onNodeWithContentDescription("Filter Lebensmittel entfernen")
        chip.assertIsEnabled()

        // Zweite Suche läuft: Die Chips der ersten sind noch zu sehen, aber gesperrt.
        searchField().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        chip.assertIsNotEnabled()

        secondAnswer.complete(ParsedQuery(foodFilter))
        waitForIdle()
        chip.assertIsEnabled()
    }

    @Test
    fun `Ladebalken heisst fuer den Screenreader Suche laeuft`() = runComposeUiTest {
        val answer = CompletableDeferred<ParsedQuery>()
        startApp { answer.await() }

        searchFor("Lebensmittel")
        onNodeWithContentDescription("Suche läuft").assertExists()

        answer.complete(ParsedQuery(foodFilter))
        waitForIdle()
        onNodeWithContentDescription("Suche läuft").assertDoesNotExist()
    }

    @Test
    fun `Strg+Plus, Strg+Minus und Strg+0 aendern die Schriftgroesse`() = runComposeUiTest {
        val app = startApp()
        val field = searchField()

        field.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Plus) } }
        assertEquals(1.15f, app.controller.textZoom)

        field.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Minus); pressKey(Key.Minus) } }
        assertEquals(0.85f, app.controller.textZoom)

        field.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Zero) } }
        assertEquals(TextZoom.DEFAULT, app.controller.textZoom)
    }

    @Test
    fun `Fokus bleibt erhalten, wenn grosse Schrift das Layout umschaltet`() = runComposeUiTest {
        val app = startApp()
        onNodeWithContentDescription(salaryRow).requestFocus()

        // Fünfmal größer: 100 % -> 200 %. Bei der Testfenster-Breite schaltet das auf das kompakte Layout.
        onNodeWithContentDescription(salaryRow).performKeyInput {
            withKeyDown(Key.CtrlLeft) { repeat(5) { pressKey(Key.Plus) } }
        }
        waitForIdle()

        assertEquals(2.0f, app.controller.textZoom)
        // Beweis, dass wirklich umgeschaltet wurde: Im kompakten Layout steht der Knopf unter dem Suchfeld.
        val field = searchField().getUnclippedBoundsInRoot()
        val button = onNodeWithText("Suchen").getUnclippedBoundsInRoot()
        assertTrue(button.top >= field.bottom, "Knopf bei ${button.top}, Feld endet bei ${field.bottom}")
        onNodeWithContentDescription(salaryRow).assertIsFocused()
    }
}
