package de.tmbn1.kitransaktionssuche.data

import de.tmbn1.kitransaktionssuche.domain.Category
import de.tmbn1.kitransaktionssuche.domain.Transaction
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlin.random.Random

/**
 * Erzeugt synthetische Kontoumsätze für 12 Kalendermonate.
 *
 * Alle Namen sind erfunden. Gleicher [seed] und gleiches `endDate` ergeben immer dieselbe Liste.
 */
class TransactionGenerator(private val seed: Long = DEFAULT_SEED) {

    /**
     * Erzeugt die Umsätze der 12 Kalendermonate bis einschließlich des Monats von [endDate].
     * Umsätze nach [endDate] (also in der Zukunft) werden weggelassen.
     * Die Liste ist nach Datum sortiert, die IDs laufen ab 1.
     */
    fun generate(endDate: LocalDate): List<Transaction> {
        // Bei jedem Aufruf neu anlegen, damit zwei Aufrufe dasselbe Ergebnis liefern.
        val random = Random(seed)
        val months = monthsUntil(endDate.yearMonth)
        val startDate = months.first().firstDay

        val drafts = buildList {
            for (month in months) {
                addAll(fixedMonthlyTransactions(month))
                addAll(randomMonthlyExpenses(month, random))
            }
            addAll(groceryPurchases(startDate, endDate, random))
        }

        return drafts
            .filter { it.date in startDate..endDate }
            .sortedBy { it.date } // stabil: gleiche Tage behalten ihre Reihenfolge
            .mapIndexed { index, transaction -> transaction.copy(id = index + 1) }
    }

    /** Die 12 Monate, die mit [lastMonth] enden, in aufsteigender Reihenfolge. */
    private fun monthsUntil(lastMonth: YearMonth): List<YearMonth> =
        (MONTH_COUNT - 1 downTo 0).map { offset -> lastMonth.minus(offset, DateTimeUnit.MONTH) }

    private fun fixedMonthlyTransactions(month: YearMonth): List<Transaction> {
        val name = "${MONTH_NAMES[month.month.ordinal]} ${month.year}"
        return listOf(
            draft(month, 1, 285_000, "Musterfirma Beispiel GmbH", "Gehalt $name", Category.GEHALT),
            draft(month, 1, -4_590, "Sicherfeld Versicherung", "Beitrag Hausrat und Haftpflicht $name", Category.VERSICHERUNG),
            draft(month, 1, -5_800, "Verkehrsverbund Musterstadt", "Monatsticket $name", Category.MOBILITAET),
            draft(month, 3, -95_000, "Wohnbau Musterstadt eG", "Miete $name", Category.MIETE),
            draft(month, 5, -8_400, "Stadtwerke Musterstadt", "Abschlag Strom $name", Category.SONSTIGES),
            draft(month, 12, -1_299, "Flimmerkiste Streaming", "Abo $name", Category.ABOS),
            draft(month, 15, -2_990, "FitWerk Studio", "Mitgliedsbeitrag $name", Category.ABOS),
            draft(month, 18, -999, "Klangwolke Musik", "Abo $name", Category.ABOS),
        )
    }

    /** Zufällige Ausgaben (Restaurant, Shopping usw.) an zufälligen Tagen des Monats. */
    private fun randomMonthlyExpenses(month: YearMonth, random: Random): List<Transaction> {
        val lastDay = month.lastDay.day
        return buildList {
            for (profile in RANDOM_PROFILES) {
                val count = random.nextInt(profile.minPerMonth, profile.maxPerMonth + 1)
                repeat(count) {
                    val day = random.nextInt(1, lastDay + 1)
                    add(
                        draft(
                            month = month,
                            day = day,
                            amountCents = -random.nextLong(profile.minCents, profile.maxCents + 1),
                            counterparty = profile.counterparties.random(random),
                            purpose = profile.purposes.random(random),
                            category = profile.category,
                        ),
                    )
                }
            }
        }
    }

    /** Zwei bis drei Lebensmitteleinkäufe pro Kalenderwoche (Montag bis Sonntag). */
    private fun groceryPurchases(startDate: LocalDate, endDate: LocalDate, random: Random): List<Transaction> {
        val result = mutableListOf<Transaction>()
        // isoDayNumber: Montag = 1 ... Sonntag = 7
        var monday = startDate.minus(startDate.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
        while (monday <= endDate) {
            val purchases = random.nextInt(2, 4) // 2 oder 3
            val days = (0..6).shuffled(random).take(purchases)
            for (offset in days) {
                result += Transaction(
                    id = 0,
                    date = monday.plus(offset, DateTimeUnit.DAY),
                    amountCents = -random.nextLong(800, 9_501),
                    counterparty = GROCERY_STORES.random(random),
                    purpose = "Kartenzahlung",
                    category = Category.LEBENSMITTEL,
                )
            }
            monday = monday.plus(1, DateTimeUnit.WEEK)
        }
        return result
    }

    /** Umsatz ohne endgültige ID; die IDs werden erst nach dem Sortieren vergeben. */
    private fun draft(
        month: YearMonth,
        day: Int,
        amountCents: Long,
        counterparty: String,
        purpose: String,
        category: Category,
    ) = Transaction(
        id = 0,
        date = LocalDate(month.year, month.month, day),
        amountCents = amountCents,
        counterparty = counterparty,
        purpose = purpose,
        category = category,
    )

    /** Beschreibt, wie oft und in welcher Höhe zufällige Ausgaben einer Kategorie anfallen. */
    private data class ExpenseProfile(
        val category: Category,
        val counterparties: List<String>,
        val purposes: List<String>,
        val minPerMonth: Int,
        val maxPerMonth: Int,
        val minCents: Long,
        val maxCents: Long,
    )

    companion object {
        const val DEFAULT_SEED = 42L
        const val MONTH_COUNT = 12

        private val MONTH_NAMES = listOf(
            "Januar", "Februar", "März", "April", "Mai", "Juni",
            "Juli", "August", "September", "Oktober", "November", "Dezember",
        )

        private val GROCERY_STORES = listOf(
            "Frischmarkt Nord",
            "Biomarkt Lindenhof",
            "Sparkorb Discount",
            "Bäckerei Goldkruste",
        )

        private val RANDOM_PROFILES = listOf(
            ExpenseProfile(
                category = Category.RESTAURANT,
                counterparties = listOf("Trattoria Sonnenhof", "Café Morgenrot", "Imbiss Ecke Hafenstraße", "Gasthaus Zum Alten Krug"),
                purposes = listOf("Kartenzahlung"),
                minPerMonth = 3, maxPerMonth = 6, minCents = 850, maxCents = 6_500,
            ),
            ExpenseProfile(
                category = Category.SHOPPING,
                counterparties = listOf("Modehaus Kranich", "Technikwelt Elektro", "Buchhandlung Seitenweise", "Versandhaus Paketblitz"),
                purposes = listOf("Kartenzahlung", "Lastschrift Bestellung"),
                minPerMonth = 1, maxPerMonth = 4, minCents = 1_500, maxCents = 18_000,
            ),
            ExpenseProfile(
                category = Category.FREIZEIT,
                counterparties = listOf("Kino Lichtspielhaus", "Schwimmbad Wellenreich", "Kletterhalle Gipfelstürmer", "Stadttheater Musterstadt"),
                purposes = listOf("Kartenzahlung", "Eintritt"),
                minPerMonth = 1, maxPerMonth = 3, minCents = 700, maxCents = 4_500,
            ),
            ExpenseProfile(
                category = Category.MOBILITAET,
                counterparties = listOf("Tankstelle Am Ring", "Fahrradwerkstatt Speiche"),
                purposes = listOf("Kartenzahlung"),
                minPerMonth = 0, maxPerMonth = 2, minCents = 1_500, maxCents = 8_000,
            ),
            ExpenseProfile(
                category = Category.SONSTIGES,
                counterparties = listOf("Apotheke am Markt", "Drogerie Seifenblase", "Friseur Scherenschnitt"),
                purposes = listOf("Kartenzahlung"),
                minPerMonth = 1, maxPerMonth = 3, minCents = 400, maxCents = 4_000,
            ),
        )
    }
}
