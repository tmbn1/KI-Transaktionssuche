package de.tmbn1.kitransaktionssuche.domain

import kotlinx.datetime.LocalDate

/**
 * Ein einzelner Kontoumsatz.
 *
 * @property amountCents Betrag in Cent: Ausgaben negativ, Eingänge positiv.
 *   Long statt Double, damit beim Summieren keine Rundungsfehler entstehen.
 * @property counterparty Empfänger bzw. Auftraggeber.
 * @property purpose Verwendungszweck.
 */
data class Transaction(
    val id: Int,
    val date: LocalDate,
    val amountCents: Long,
    val counterparty: String,
    val purpose: String,
    val category: Category,
)
