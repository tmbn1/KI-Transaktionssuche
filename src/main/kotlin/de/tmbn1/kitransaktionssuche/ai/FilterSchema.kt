package de.tmbn1.kitransaktionssuche.ai

import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.search.Aggregation
import de.tmbn1.kitransaktionssuche.search.Direction
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Alle Felder des Filters; jedes muss in der Antwort des Modells vorkommen. */
private val FIELDS = listOf(
    "categories", "counterparty", "dateFrom", "dateTo",
    "minAmountEuro", "maxAmountEuro", "direction", "aggregation",
)

/**
 * JSON-Schema des Filters, geht als `format` an Ollama. Das Modell kann dann nur noch JSON
 * in genau dieser Form erzeugen.
 *
 * Die erlaubten Werte kommen direkt aus den Enums ([Category], [Direction], [Aggregation]),
 * so passen Schema und Code immer zusammen.
 *
 * `buildJsonObject { ... }` ist eine Kotlin-DSL: Innerhalb der geschweiften Klammern ist ein
 * [JsonObjectBuilder] der Empfänger, deshalb kann man `put(...)` direkt aufrufen.
 */
fun filterSchema(): JsonObject = buildJsonObject {
    put("type", "object")
    putJsonObject("properties") {
        putJsonObject("categories") {
            put("type", "array")
            putJsonObject("items") {
                put("type", "string")
                putEnum(Category.entries)
            }
        }
        putNullable("counterparty", "string")
        putNullable("dateFrom", "string")
        putNullable("dateTo", "string")
        putNullable("minAmountEuro", "number")
        putNullable("maxAmountEuro", "number")
        putJsonObject("direction") {
            put("type", "string")
            putEnum(Direction.entries)
        }
        putJsonObject("aggregation") {
            put("type", "string")
            putEnum(Aggregation.entries)
        }
    }
    putJsonArray("required") { FIELDS.forEach { add(it) } }
}

/** `"name": { "type": [type, "null"] }` */
private fun JsonObjectBuilder.putNullable(name: String, type: String) {
    putJsonObject(name) {
        putJsonArray("type") {
            add(type)
            add("null")
        }
    }
}

/** `"enum": [...]` mit den Namen der Enum-Werte. */
private fun JsonObjectBuilder.putEnum(values: List<Enum<*>>) {
    putJsonArray("enum") { values.forEach { add(it.name) } }
}
