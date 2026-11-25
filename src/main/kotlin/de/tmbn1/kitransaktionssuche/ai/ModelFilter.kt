package de.tmbn1.kitransaktionssuche.ai

import kotlinx.serialization.Serializable

/**
 * Der Filter genau so, wie das Sprachmodell ihn als JSON liefert (siehe [filterSchema]).
 *
 * Absichtlich „roh“: Daten als String, Beträge als Euro-[Double], Aufzählungen als String.
 * So scheitert das Einlesen nicht schon an einem einzelnen falschen Wert; geprüft und
 * umgewandelt wird erst in [validateFilter].
 *
 * `@Serializable` lässt das Kotlin-Compiler-Plugin den Code zum Lesen und Schreiben von JSON erzeugen.
 * Die Standardwerte greifen, wenn ein Feld in der Antwort fehlt.
 */
@Serializable
data class ModelFilter(
    val categories: List<String> = emptyList(),
    val counterparty: String? = null,
    val dateFrom: String? = null,
    val dateTo: String? = null,
    val minAmountEuro: Double? = null,
    val maxAmountEuro: Double? = null,
    val direction: String = "ANY",
    val aggregation: String = "LIST",
)
