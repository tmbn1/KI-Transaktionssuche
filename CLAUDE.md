# KI-Transaktionssuche
Desktop-App (Kotlin/JVM, Compose for Desktop), Portfolio-Projekt.
Fahrplan: docs/FAHRPLAN.md (nur lokal, docs/ ist per .gitignore nicht im Repository). Arbeite immer nur an der Phase, die ich nenne.

## Regeln
- Kein Kotlin Multiplatform: reines Kotlin-JVM-Projekt, Gradle mit Kotlin DSL, Versionen in gradle/libs.versions.toml
- Nur synthetische Testdaten, keine echten Bank-, Marken- oder Händlernamen
- Das lokale Sprachmodell (Ollama) erzeugt nur den Suchfilter; Filtern und Summieren macht die App
- Beträge als Long in Cent
- Zu jeder Logikänderung Tests; ./gradlew build muss grün sein
- Zeig mir vor jeder Phase deinen Plan und erkläre neue Kotlin-Konzepte kurz, ich lerne Kotlin gerade
- Keine Commits ohne meine Freigabe