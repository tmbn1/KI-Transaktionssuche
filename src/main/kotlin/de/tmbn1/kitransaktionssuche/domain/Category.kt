package de.tmbn1.kitransaktionssuche.domain

/**
 * Kategorie eines Umsatzes.
 *
 * Die Namen der Werte (z. B. LEBENSMITTEL) entsprechen genau den Werten im JSON-Schema,
 * das später an das Sprachmodell geht. [label] ist der Anzeigetext für die Oberfläche.
 */
enum class Category(val label: String) {
    LEBENSMITTEL("Lebensmittel"),
    RESTAURANT("Restaurant"),
    MIETE("Miete"),
    GEHALT("Gehalt"),
    MOBILITAET("Mobilität"),
    ABOS("Abos"),
    SHOPPING("Shopping"),
    VERSICHERUNG("Versicherung"),
    FREIZEIT("Freizeit"),
    SONSTIGES("Sonstiges"),
}
