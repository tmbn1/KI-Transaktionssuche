package de.tmbn1.kitransaktionssuche.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.tmbn1.kitransaktionssuche.ai.FilterSource
import de.tmbn1.kitransaktionssuche.domain.Transaction
import de.tmbn1.kitransaktionssuche.search.Aggregation
import de.tmbn1.kitransaktionssuche.search.SearchResult

/**
 * Die ganze App ohne Fenster: Farben, Schriftgröße und Suchoberfläche.
 * Getrennt vom Fenster, damit die UI-Tests genau das prüfen, was die App anzeigt.
 */
@Composable
fun TransactionSearchApp(stateHolder: SearchStateHolder, controller: AppController) {
    MaterialTheme(colorScheme = AppColorScheme) {
        // CompositionLocalProvider gibt allen Composables darunter einen anderen Wert für LocalDensity.
        // Die Schriftgröße (sp) hängt an fontScale, Abstände (dp) bleiben gleich.
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = controller.textZoom)) {
            Surface(modifier = Modifier.fillMaxSize()) {
                SearchScreen(stateHolder, controller.searchFocus)
            }
        }
    }
}

/**
 * Gesamte Suchoberfläche: Suchfeld, Ladeanzeige, Filter-Chips, Hinweise, Ergebniszeile und Umsatzliste.
 *
 * Tastatur: Tab/Shift+Tab wechseln zwischen den Elementen, Pfeil hoch/runter zwischen den Umsätzen,
 * Esc springt von überall zurück ins Suchfeld und leert es dort.
 */
@Composable
fun SearchScreen(stateHolder: SearchStateHolder, searchFocus: FocusRequester) {
    val state by stateHolder.state.collectAsState()
    var searchFieldFocused by remember { mutableStateOf(false) }

    // BoxWithConstraints verrät seinem Inhalt die verfügbare Breite (maxWidth).
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            // onPreviewKeyEvent sieht die Taste, bevor das fokussierte Kind sie bekommt.
            // Esc außerhalb des Suchfelds: zurück ins Suchfeld. Im Suchfeld behandelt das Feld Esc selbst.
            .onPreviewKeyEvent { event ->
                if (event.isKeyDown(Key.Escape) && !searchFieldFocused) {
                    searchFocus.requestFocus()
                    true
                } else {
                    false
                }
            },
    ) {
        val compact = isCompactWidth(maxWidth, LocalDensity.current.fontScale)
        // Beim Start steht der Cursor im Suchfeld, man kann sofort lostippen. Erst hier, im Inhalt von
        // BoxWithConstraints, denn dieser Inhalt (mit dem Suchfeld) entsteht etwas später als der Rest.
        LaunchedEffect(Unit) { searchFocus.requestFocus() }
        Column(modifier = Modifier.fillMaxSize()) {
            Text("KI-Transaktionssuche", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Demo mit synthetischen Testdaten",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.padding(top = 12.dp))

            SearchBar(
                compact = compact,
                query = state.query,
                isLoading = state.isLoading,
                searchFocus = searchFocus,
                onFocusChange = { searchFieldFocused = it },
                onQueryChange = stateHolder::onQueryChange,
                onSearch = stateHolder::search,
                onClear = stateHolder::clear,
            )
            LoadingIndicator(state.isLoading)

            ActiveFilterChips(
                chips = filterChips(state.filter),
                source = state.source,
                enabled = !state.isLoading,
                onRemove = { chip ->
                    stateHolder.removeChip(chip)
                    // Der Chip verschwindet und mit ihm der Fokus; das Suchfeld ist ein sicherer Ort dafür.
                    searchFocus.requestFocus()
                },
            )
            Notices(state.source, state.notices)
            Spacer(Modifier.padding(top = 8.dp))

            ResultSummary(state.result, state.filter.aggregation)
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            TransactionList(state.result.transactions, compact)
        }
    }
}

/** Unterhalb dieser Breite (bei normaler Schrift) wird die Oberfläche einspaltig. */
private val COMPACT_BELOW = 520.dp

/**
 * `true`, wenn die verfügbare Breite für Datum, Empfänger und Betrag nebeneinander nicht reicht.
 * Die Grenze wächst mit der Schriftgröße: Bei doppelter Schrift wird schon bei 1040 dp umgestellt.
 */
fun isCompactWidth(availableWidth: Dp, fontScale: Float): Boolean = availableWidth < COMPACT_BELOW * fontScale

/**
 * Suchfeld mit Knopf; im kompakten Layout steht der Knopf unter dem Feld.
 * Enter im Feld startet die Suche, Esc leert das Feld und zeigt wieder alle Umsätze.
 * Während einer Suche ist der Knopf gesperrt.
 */
@Composable
private fun SearchBar(
    compact: Boolean,
    query: String,
    isLoading: Boolean,
    searchFocus: FocusRequester,
    onFocusChange: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
) {
    // Das Suchfeld steht in beiden Layouts an derselben Stelle im Code. Compose erkennt es so als
    // dasselbe Element wieder und es behält den Fokus, wenn das Layout umschaltet (z. B. durch Strg+Plus).
    Column {
        Row(verticalAlignment = Alignment.Top) {
            SearchField(query, searchFocus, onFocusChange, onQueryChange, onSearch, onClear, Modifier.weight(1f))
            if (!compact) {
                Spacer(Modifier.width(8.dp))
                // Gleicher Abstand nach oben wie das Textfeld (ohne Beschriftung über der Umrandung).
                SearchButton(isLoading, onSearch, Modifier.padding(top = 5.dp))
            }
        }
        if (compact) SearchButton(isLoading, onSearch, Modifier.align(Alignment.End))
    }
}

@Composable
private fun SearchField(
    query: String,
    searchFocus: FocusRequester,
    onFocusChange: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        label = { Text("Frage oder Stichwort") },
        supportingText = { Text("z. B. „Wie viel habe ich im Oktober für Lebensmittel ausgegeben?“") },
        singleLine = true,
        modifier = modifier
            .focusRequester(searchFocus)
            .onFocusChanged { onFocusChange(it.isFocused) }
            .onPreviewKeyEvent { event ->
                // true = Taste verarbeitet, sonst an das Textfeld weiterreichen
                when {
                    event.isKeyDown(Key.Enter) -> {
                        onSearch()
                        true
                    }
                    event.isKeyDown(Key.Escape) -> {
                        onClear()
                        true
                    }
                    else -> false
                }
            },
    )
}

@Composable
private fun SearchButton(isLoading: Boolean, onSearch: () -> Unit, modifier: Modifier) {
    Button(onClick = onSearch, enabled = !isLoading, modifier = modifier.focusRing(CircleShape)) {
        Text("Suchen")
    }
}

/**
 * Ladebalken während der Anfrage; sonst ein gleich hoher Platzhalter, damit nichts springt.
 * Der Screenreader nennt den Balken „Suche läuft“.
 */
@Composable
private fun LoadingIndicator(isLoading: Boolean) {
    val modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(4.dp)
    if (isLoading) {
        LinearProgressIndicator(modifier = modifier.semantics { contentDescription = "Suche läuft" })
    } else {
        Spacer(modifier)
    }
}

/**
 * Der aktive Filter als Chips; ein Klick oder Enter auf einen Chip entfernt dieses Kriterium.
 * Der Screenreader liest „Filter Lebensmittel entfernen“ statt nur „Lebensmittel“ und „✕“.
 * Während einer Suche sind die Chips gesperrt ([enabled] = false), weil gleich neue kommen.
 */
@Composable
private fun ActiveFilterChips(
    chips: List<FilterChip>,
    source: FilterSource,
    enabled: Boolean,
    onRemove: (FilterChip) -> Unit,
) {
    if (chips.isEmpty()) return
    val caption = if (source == FilterSource.AI) "Von der KI erkannt:" else "Stichwortsuche:"
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(caption, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 4.dp))
        for (chip in chips) {
            InputChip(
                selected = false,
                onClick = { onRemove(chip) },
                enabled = enabled,
                label = { Text(chip.label) },
                // clearAndSetSemantics {} ohne Inhalt: Das ✕ ist nur Deko und wird nicht vorgelesen.
                trailingIcon = { Text("✕", modifier = Modifier.clearAndSetSemantics {}) },
                modifier = Modifier
                    .focusRing()
                    .semantics { contentDescription = "Filter ${chip.label} entfernen" },
            )
        }
    }
}

/** Hinweise zur letzten Suche, z. B. dass die Stichwortsuche statt der KI geantwortet hat. */
@Composable
private fun Notices(source: FilterSource, notices: List<String>) {
    if (notices.isEmpty()) return
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (source == FilterSource.KEYWORD) {
                Text("Ergebnis der Stichwortsuche statt der KI", fontWeight = FontWeight.SemiBold)
            }
            for (notice in notices) {
                Text(notice, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * Ergebniszeile, z. B. „42 Umsätze · Summe -1.234,56 €“.
 * Fragt der Nutzer „wie viel“ (SUM), steht die Summe fett vorn; bei „wie oft“ (COUNT) die Anzahl.
 */
@Composable
private fun ResultSummary(result: SearchResult, aggregation: Aggregation) {
    val countText = if (result.count == 1) "1 Umsatz" else "${result.count} Umsätze"
    val sumText = "Summe ${result.totalCents.formatEuro()}"
    val text = when (aggregation) {
        Aggregation.SUM -> buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(sumText) }
            append(" · $countText")
        }
        Aggregation.COUNT -> buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(countText) }
            append(" · $sumText")
        }
        Aggregation.LIST -> buildAnnotatedString { append("$countText · $sumText") }
    }
    Text(text, style = MaterialTheme.typography.titleMedium)
}

/** Umsatzliste; LazyColumn erzeugt nur die Zeilen, die gerade sichtbar sind. */
@Composable
private fun TransactionList(transactions: List<Transaction>, compact: Boolean) {
    if (transactions.isEmpty()) {
        Text("Keine passenden Umsätze gefunden.", modifier = Modifier.padding(vertical = 16.dp))
        return
    }
    LazyColumn {
        // key: Compose erkennt Zeilen an der ID wieder, auch wenn sich die Liste ändert.
        items(transactions, key = { it.id }) { transaction ->
            TransactionRow(transaction, compact)
        }
    }
}

/**
 * Eine Umsatzzeile. Breit: Datum | Empfänger und Zweck | Betrag nebeneinander.
 * Kompakt: Datum und Betrag oben, Empfänger und Zweck darunter über die volle Breite.
 *
 * Für Tastatur und Screenreader ist die Zeile ein einziges Element: per Tab oder Pfeiltasten
 * erreichbar, mit sichtbarem Fokusrahmen, und vorgelesen wird ein ganzer Satz ([spokenDescription]).
 */
@Composable
private fun TransactionRow(transaction: Transaction, compact: Boolean) {
    val focusManager = LocalFocusManager.current
    val modifier = Modifier
        .fillMaxWidth()
        .focusRing(MaterialTheme.shapes.small)
        .focusable()
        // Pfeiltasten springen zur Zeile darüber/darunter; die Liste scrollt automatisch mit.
        .onKeyEvent { event ->
            when {
                event.isKeyDown(Key.DirectionDown) -> focusManager.moveFocus(FocusDirection.Down)
                event.isKeyDown(Key.DirectionUp) -> focusManager.moveFocus(FocusDirection.Up)
                else -> false
            }
        }
        // Ersetzt die Einzeltexte für den Screenreader durch einen Satz.
        .clearAndSetSemantics { contentDescription = spokenDescription(transaction) }
        .padding(horizontal = 4.dp, vertical = 6.dp)

    // Die Box mit Fokus und Semantik bleibt in beiden Layouts dieselbe, nur ihr Inhalt wechselt.
    // So bleibt der Fokus auf der Zeile, wenn das Layout umschaltet.
    Box(modifier) {
        if (compact) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DateText(transaction, Modifier.weight(1f))
                    AmountText(transaction)
                }
                CounterpartyAndPurpose(transaction)
            }
        } else {
            // Breite der Datumsspalte in sp statt dp: Sie wächst mit der Schriftgröße mit.
            val dateWidth = with(LocalDensity.current) { 92.sp.toDp() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                DateText(transaction, Modifier.width(dateWidth))
                // weight(1f): Empfänger und Zweck bekommen den Rest der Breite und brechen notfalls um.
                // Datum und Betrag werden zuerst gemessen und daher nie abgeschnitten.
                CounterpartyAndPurpose(transaction, Modifier.weight(1f).padding(end = 8.dp))
                AmountText(transaction)
            }
        }
    }
}

@Composable
private fun DateText(transaction: Transaction, modifier: Modifier) {
    Text(transaction.date.formatGerman(), style = MaterialTheme.typography.bodyMedium, modifier = modifier)
}

@Composable
private fun CounterpartyAndPurpose(transaction: Transaction, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(transaction.counterparty, fontWeight = FontWeight.SemiBold)
        Text(
            "${transaction.purpose} · ${transaction.category.label}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Ausgaben rot und mit Minuszeichen, die Bedeutung hängt also nie nur an der Farbe. */
@Composable
private fun AmountText(transaction: Transaction) {
    Text(
        transaction.amountCents.formatEuro(),
        color = if (transaction.amountCents < 0) ExpenseColor else MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.SemiBold,
        softWrap = false,
    )
}

private fun KeyEvent.isKeyDown(key: Key): Boolean = type == KeyEventType.KeyDown && this.key == key
