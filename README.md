# KI-Transaktionssuche

Eine Desktop-App auf Kotlin/JVM-Basis mit Compose for Desktop und Material 3.

## Voraussetzungen

- JDK 21
- [Ollama](https://ollama.com) mit einem lokalen Sprachmodell für die KI-Suche (optional:
  ohne Ollama antwortet die Stichwortsuche)

## KI-Suche einrichten

Ein lokales Sprachmodell übersetzt die Frage in einen Suchfilter; Filtern und Summieren macht
die App selbst. Es verlassen keine Daten den Rechner.

```shell
ollama pull qwen3.5:4b   # Modell einmalig laden
ollama serve             # Ollama starten, falls es nicht schon im Hintergrund läuft
```

Standardmäßig fragt die App `qwen3.5:4b` unter `http://localhost:11434`. Beides lässt sich
über Umgebungsvariablen ändern:

| Variable       | Standard                 |
| -------------- | ------------------------ |
| `OLLAMA_MODEL` | `qwen3.5:4b`             |
| `OLLAMA_URL`   | `http://localhost:11434` |

Antwortet das Modell nicht innerhalb von 20 Sekunden oder liefert es keinen brauchbaren Filter,
übernimmt die Stichwortsuche, und die App zeigt einen Hinweis. Die erste Anfrage nach dem Start
dauert länger, weil Ollama das Modell erst in den Speicher lädt.

## Barrierefreiheit

Die App ist komplett per Tastatur bedienbar (Strg+F springt ins Suchfeld, Esc zurück, Strg+Plus
vergrößert die Schrift) und liest jeden Umsatz für Screenreader als ganzen Satz vor. Details,
automatische Tests und das Protokoll für den Test mit NVDA stehen in
[BARRIEREFREIHEIT.md](BARRIEREFREIHEIT.md).

## Evaluation

50 Testfragen messen, wie gut das Modell Fragen in Filter übersetzt. Mit Prompt V2 liefern auf den
zurückgehaltenen Testfragen 88 % der Filter genau die richtigen Umsätze. Details, Fehlerfälle und
der Vergleich der Prompt-Versionen stehen in [eval/ERGEBNISSE.md](eval/ERGEBNISSE.md).

```shell
./gradlew evaluate --args="--prompt V2 --split test"   # braucht ein laufendes Ollama
```

## Starten

Unter Windows:

```powershell
.\gradlew.bat run
```

Unter macOS oder Linux:

```shell
./gradlew run
```

Den Build kannst du mit `.\gradlew.bat build` (Windows) beziehungsweise
`./gradlew build` (macOS/Linux) prüfen.
