plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
}

group = "de.tmbn1"
version = "1.0-SNAPSHOT"

repositories {
    google()
    mavenCentral()
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(libs.compose.material3)
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    // UI-Tests ohne sichtbares Fenster (runComposeUiTest)
    testImplementation(libs.compose.ui.test)
}

kotlin {
    jvmToolchain(21)
}

// Source-Set "eval" (src/eval/kotlin): Evaluation der KI-Suche gegen ein echtes Modell.
// Es sieht den App-Code, landet aber nicht in der App-JAR, weil nur "main" ausgeliefert wird.
sourceSets {
    val eval by creating {
        compileClasspath += main.get().output
        runtimeClasspath += main.get().output
    }
    // Die Tests dürfen auch den Eval-Code verwenden; so wird die Bewertungslogik mitgetestet.
    test {
        compileClasspath += eval.output
        runtimeClasspath += eval.output
    }
}

// eval bekommt dieselben Bibliotheken wie die App (Ktor, Serialization, ...).
configurations["evalImplementation"].extendsFrom(configurations.implementation.get())

tasks.test {
    useJUnitPlatform()
}

// Führt die Testfragen aus eval/questions.json gegen Ollama aus, z. B.:
// ./gradlew evaluate --args="--prompt V1 --split dev"
// Nicht Teil von build und nicht in der CI, weil dort kein Modell läuft.
tasks.register<JavaExec>("evaluate") {
    group = "verification"
    description = "Misst die KI-Suche mit den Testfragen aus eval/questions.json (braucht Ollama)."
    classpath = sourceSets["eval"].runtimeClasspath
    mainClass = "de.tmbn1.kitransaktionssuche.eval.EvalMainKt"
    workingDir = projectDir
}

compose.desktop {
    application {
        mainClass = "de.tmbn1.kitransaktionssuche.MainKt"
    }
}
