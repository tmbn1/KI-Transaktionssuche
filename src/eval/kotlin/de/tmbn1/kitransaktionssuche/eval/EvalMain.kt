package de.tmbn1.kitransaktionssuche.eval

import de.tmbn1.kitransaktionssuche.ai.OllamaConfig
import de.tmbn1.kitransaktionssuche.ai.OllamaQueryParser
import de.tmbn1.kitransaktionssuche.ai.PromptVersion
import de.tmbn1.kitransaktionssuche.ai.QueryParseException
import de.tmbn1.kitransaktionssuche.ai.SmartSearch
import de.tmbn1.kitransaktionssuche.ai.createOllamaHttpClient
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.system.exitProcess
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/**
 * Einstellungen eines Evaluationslaufs.
 *
 * @property split `null` = alle Fragen.
 * @property model `null` = Modell aus `OLLAMA_MODEL` bzw. der Standard der App.
 */
data class EvalOptions(
    val prompt: PromptVersion = PromptVersion.CURRENT,
    val split: Split? = Split.DEV,
    val model: String? = null,
    val questionsFile: Path = DEFAULT_QUESTIONS_FILE,
    val outputDir: Path = Path.of("eval", "results"),
) {
    val splitName: String get() = split?.name?.lowercase() ?: "alle"
}

const val USAGE = """Aufruf: ./gradlew evaluate --args="[--prompt V1|V2] [--split dev|test|alle] [--model NAME]""""

/**
 * Liest die Kommandozeile, z. B. `--prompt V1 --split test`.
 * @throws IllegalArgumentException bei unbekannten oder unvollständigen Angaben.
 */
fun parseEvalOptions(args: List<String>): EvalOptions {
    require(args.size % 2 == 0) { "Jede Option braucht einen Wert. $USAGE" }
    var options = EvalOptions()
    // chunked(2) macht aus [a, b, c, d] die Paare [a, b] und [c, d].
    for ((name, value) in args.chunked(2)) {
        options = when (name) {
            "--prompt" -> options.copy(
                prompt = PromptVersion.entries.find { it.name.equals(value, ignoreCase = true) }
                    ?: throw IllegalArgumentException("Unbekannte Prompt-Version: $value. $USAGE"),
            )
            "--split" -> options.copy(
                split = when (value.lowercase()) {
                    "dev" -> Split.DEV
                    "test" -> Split.TEST
                    "alle" -> null
                    else -> throw IllegalArgumentException("Unbekannter Split: $value. $USAGE")
                },
            )
            "--model" -> options.copy(model = value)
            else -> throw IllegalArgumentException("Unbekannte Option: $name. $USAGE")
        }
    }
    return options
}

/**
 * Startpunkt der Evaluation (`./gradlew evaluate`).
 *
 * `runBlocking` startet eine Coroutine und wartet, bis sie fertig ist. So kann die normale
 * `main`-Funktion die suspend-Funktionen der Suche aufrufen. In der App übernimmt das Compose.
 */
fun main(args: Array<String>): Unit = runBlocking {
    val options = try {
        parseEvalOptions(args.toList())
    } catch (e: IllegalArgumentException) {
        System.err.println(e.message)
        exitProcess(2)
    }

    val environment = OllamaConfig.fromEnvironment()
    val config = options.model?.let { environment.copy(model = it) } ?: environment
    val questions = loadQuestions(options.questionsFile)
        .filter { options.split == null || it.split == options.split }
    if (questions.isEmpty()) {
        System.err.println("Keine Fragen in ${options.questionsFile} für ${options.splitName}.")
        exitProcess(1)
    }

    println("Prompt ${options.prompt}, Modell ${config.model}, ${options.splitName}: ${questions.size} Fragen")

    // use schließt den HttpClient am Ende, auch wenn eine Exception fliegt.
    createOllamaHttpClient().use { httpClient ->
        val parser = OllamaQueryParser(httpClient, config, options.prompt)
        warmUp(parser, questions.first().today)

        val results = runEvaluation(questions, SmartSearch(parser)) { index, result ->
            val status = if (result.resultCorrect) "ok    " else "FALSCH"
            println("[${index + 1}/${questions.size}] $status ${result.duration.formatSeconds()}  ${result.question.id}")
        }

        val info = RunInfo(
            promptName = options.prompt.name,
            model = config.model,
            splitName = options.splitName,
            date = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString(),
        )
        val file = options.outputDir.resolve("${options.prompt.name.lowercase()}-${options.splitName}.md")
        options.outputDir.createDirectories()
        file.writeText(renderReport(info, results))

        println()
        println(summaryTableHeader())
        println(summaryTableRow("Prompt ${options.prompt}, ${config.model}", summarize(results)))
        println()
        println("Bericht: $file")
    }
}

/**
 * Eine erste Anfrage, die nicht mitgemessen wird: Ollama lädt dabei das Modell in den Speicher.
 * Klappt sie nicht, bricht die Evaluation ab, statt 50-mal die Stichwortsuche zu messen.
 */
private suspend fun warmUp(parser: OllamaQueryParser, today: LocalDate) {
    print("Lade Modell ... ")
    try {
        withTimeout(3.minutes) { parser.parse("Wie viel habe ich letzten Monat ausgegeben?", today) }
        println("fertig")
    } catch (e: QueryParseException) {
        println()
        System.err.println(e.message)
        exitProcess(1)
    } catch (e: TimeoutCancellationException) {
        println()
        System.err.println("Das Modell hat nicht innerhalb von drei Minuten geantwortet.")
        exitProcess(1)
    }
}
