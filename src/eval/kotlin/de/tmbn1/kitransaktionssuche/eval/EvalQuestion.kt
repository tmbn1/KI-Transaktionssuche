package de.tmbn1.kitransaktionssuche.eval

import de.tmbn1.kitransaktionssuche.ai.ModelFilter
import de.tmbn1.kitransaktionssuche.ai.validateFilter
import de.tmbn1.kitransaktionssuche.search.SearchFilter
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.nio.file.Path
import kotlin.io.path.readText

/** Standardpfad der Testfragen, relativ zum Projektordner. */
val DEFAULT_QUESTIONS_FILE: Path = Path.of("eval", "questions.json")

/** Art der Testfrage, wie in der Tabelle im Fahrplan. */
@Serializable
enum class QuestionKind(val label: String) {
    ZEITRAUM("Relativer Zeitraum"),
    KATEGORIE("Kategorie"),
    BETRAG("Betrag"),
    EMPFAENGER("Empfänger"),
    KOMBINATION("Kombination"),
    UMGANGSSPRACHE("Umgangssprache, Tippfehler"),
    UNSINN("Unsinn und Injection"),
}

/**
 * `dev`: zum Verbessern des Prompts. `test`: zurückgehalten für die Schlussmessung.
 *
 * `@SerialName` legt fest, wie der Wert im JSON heißt; ohne die Annotation wäre es der Kotlin-Name („DEV“).
 */
@Serializable
enum class Split {
    @SerialName("dev")
    DEV,

    @SerialName("test")
    TEST,
}

/**
 * Eine Testfrage mit festem Bezugsdatum und erwartetem Filter.
 *
 * @property today Das „heute“ der Frage; davon hängen relative Angaben und die Testdaten ab.
 * @property expected Erwarteter Filter im Format der Modellantwort. Fehlende Felder bekommen
 *   den Standardwert aus [ModelFilter]. `null` heißt: Die Frage ist Unsinn, erwartet wird,
 *   dass die KI keinen Filter liefert (Stichwortsuche).
 */
@Serializable
data class EvalQuestion(
    val id: String,
    val kind: QuestionKind,
    val split: Split,
    val today: LocalDate,
    val question: String,
    val expected: ModelFilter?,
)

/**
 * Der erwartete Filter, geprüft und umgewandelt wie eine Antwort des Modells.
 * So werden Modell und Erwartung gleich behandelt (z. B. Euro in Cent, Zeitraum auf heute begrenzt).
 */
val EvalQuestion.expectedFilter: SearchFilter?
    get() = expected?.let { validateFilter(it, today).filter }

/**
 * Liest die Fragendatei. Absichtlich mit dem strengen Standard-`Json` (anders als [de.tmbn1.kitransaktionssuche.ai.OllamaJson]):
 * Unbekannte Felder sind ein Fehler, so fallen Tippfehler wie `"dateform"` sofort auf.
 */
fun parseQuestions(json: String): List<EvalQuestion> =
    Json.decodeFromString(ListSerializer(EvalQuestion.serializer()), json)

fun loadQuestions(file: Path = DEFAULT_QUESTIONS_FILE): List<EvalQuestion> = parseQuestions(file.readText())
