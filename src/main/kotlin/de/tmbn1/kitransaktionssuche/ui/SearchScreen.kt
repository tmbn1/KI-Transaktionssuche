package de.tmbn1.kitransaktionssuche.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import de.tmbn1.kitransaktionssuche.ai.FilterSource
import de.tmbn1.kitransaktionssuche.domain.Transaction
import de.tmbn1.kitransaktionssuche.search.Aggregation
import de.tmbn1.kitransaktionssuche.search.SearchResult

/** Dunkles Rot für Ausgaben. Zusätzlich zeigt das Minuszeichen die Ausgabe an, nicht nur die Farbe. */
private val ExpenseColor = Color(0xFFB3261E)

/** Gesamte Suchoberfläche: Suchfeld, Ladeanzeige, Filter-Chips, Hinweise, Ergebniszeile und Umsatzliste. */
@Composable
fun SearchScreen(stateHolder: SearchStateHolder) {
    val state by stateHolder.state.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("KI-Transaktionssuche", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Demo mit synthetischen Testdaten",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.padding(top = 12.dp))

        SearchBar(
            query = state.query,
            isLoading = state.isLoading,
            onQueryChange = stateHolder::onQueryChange,
            onSearch = stateHolder::search,
        )
        LoadingIndicator(state.isLoading)

        ActiveFilterChips(
            chips = filterChips(state.filter),
            source = state.source,
            onRemove = stateHolder::removeChip,
        )
        Notices(state.source, state.notices)
        Spacer(Modifier.padding(top = 8.dp))

        ResultSummary(state.result, state.filter.aggregation)
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        TransactionList(state.result.transactions)
    }
}

/** Suchfeld mit Knopf; Enter im Feld startet ebenfalls die Suche. Während einer Suche ist der Knopf gesperrt. */
@Composable
private fun SearchBar(query: String, isLoading: Boolean, onQueryChange: (String) -> Unit, onSearch: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("Frage oder Stichwort, z. B. „Wie viel habe ich im Oktober für Lebensmittel ausgegeben?“") },
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .onPreviewKeyEvent { event ->
                    // true = Taste verarbeitet, sonst an das Textfeld weiterreichen
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Enter) {
                        onSearch()
                        true
                    } else {
                        false
                    }
                },
        )
        Spacer(Modifier.width(8.dp))
        Button(onClick = onSearch, enabled = !isLoading) { Text("Suchen") }
    }
}

/** Ladebalken während der Anfrage; sonst ein gleich hoher Platzhalter, damit nichts springt. */
@Composable
private fun LoadingIndicator(isLoading: Boolean) {
    val modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(4.dp)
    if (isLoading) LinearProgressIndicator(modifier = modifier) else Spacer(modifier)
}

/** Der aktive Filter als Chips; ein Klick auf einen Chip entfernt dieses Kriterium. */
@Composable
private fun ActiveFilterChips(chips: List<FilterChip>, source: FilterSource, onRemove: (FilterChip) -> Unit) {
    if (chips.isEmpty()) return
    val caption = if (source == FilterSource.AI) "Von der KI erkannt:" else "Stichwörter:"
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(caption, style = MaterialTheme.typography.labelLarge)
        for (chip in chips) {
            InputChip(
                selected = false,
                onClick = { onRemove(chip) },
                label = { Text(chip.label) },
                trailingIcon = { Text("✕") },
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
private fun TransactionList(transactions: List<Transaction>) {
    if (transactions.isEmpty()) {
        Text("Keine passenden Umsätze gefunden.", modifier = Modifier.padding(vertical = 16.dp))
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // key: Compose erkennt Zeilen an der ID wieder, auch wenn sich die Liste ändert.
        items(transactions, key = { it.id }) { transaction ->
            TransactionRow(transaction)
        }
    }
}

/** Eine Zeile: Datum, Empfänger, Verwendungszweck und Kategorie, Betrag rechts. */
@Composable
private fun TransactionRow(transaction: Transaction) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            transaction.date.formatGerman(),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(96.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(transaction.counterparty, fontWeight = FontWeight.SemiBold)
            Text(
                "${transaction.purpose} · ${transaction.category.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            transaction.amountCents.formatEuro(),
            color = if (transaction.amountCents < 0) ExpenseColor else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
