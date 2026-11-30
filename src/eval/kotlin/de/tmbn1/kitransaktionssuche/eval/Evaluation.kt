package de.tmbn1.kitransaktionssuche.eval

import de.tmbn1.kitransaktionssuche.ai.SmartSearch
import de.tmbn1.kitransaktionssuche.data.TransactionGenerator
import de.tmbn1.kitransaktionssuche.domain.Transaction
import kotlinx.datetime.LocalDate
import kotlin.time.TimeSource
import kotlin.time.measureTimedValue

/**
 * Stellt alle [questions] nacheinander an [smartSearch] und bewertet die Antworten.
 *
 * Geht über [SmartSearch] statt direkt an den Parser, damit genau das gemessen wird, was die App
 * tut: mit Zeitlimit, Validierung und Stichwort-Fallback.
 *
 * @param onResult wird nach jeder Frage aufgerufen (für eine Fortschrittsanzeige).
 */
suspend fun runEvaluation(
    questions: List<EvalQuestion>,
    smartSearch: SmartSearch,
    generator: TransactionGenerator = TransactionGenerator(),
    timeSource: TimeSource = TimeSource.Monotonic,
    onResult: (index: Int, result: QuestionResult) -> Unit = { _, _ -> },
): List<QuestionResult> {
    // Testdaten je Bezugsdatum nur einmal erzeugen; getOrPut legt den Eintrag an, wenn er fehlt.
    val transactionsByDay = mutableMapOf<LocalDate, List<Transaction>>()

    // mapIndexed ist eine inline-Funktion, deshalb darf im Lambda eine suspend-Funktion aufgerufen werden.
    return questions.mapIndexed { index, question ->
        val transactions = transactionsByDay.getOrPut(question.today) { generator.generate(endDate = question.today) }
        // measureTimedValue liefert das Ergebnis des Blocks und die gemessene Dauer zusammen.
        val (interpretation, duration) = timeSource.measureTimedValue {
            smartSearch.interpret(question.question, question.today)
        }
        scoreQuestion(question, interpretation, duration, transactions).also { onResult(index, it) }
    }
}
