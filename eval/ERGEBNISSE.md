# Evaluation der KI-Suche

Wie gut übersetzt ein lokales Sprachmodell deutsche Fragen in einen Suchfilter? Gemessen mit
50 Testfragen, Modell `qwen3.5:4b` über Ollama, Temperatur 0, gemessen am 27.11.2026.

## Ergebnis

| Variante | Fragen | Ergebnis korrekt | Exakter Treffer | Fallback-Quote | Antwortzeit (Median) |
| --- | --- | --- | --- | --- | --- |
| Prompt V1, dev | 33 | 82 % (27/33) | 52 % (17/33) | 0 % | 0,9 s |
| Prompt V2, dev | 33 | 97 % (32/33) | 82 % (27/33) | 0 % | 0,8 s |
| **Prompt V1, test** | 17 | **88 % (15/17)** | **65 % (11/17)** | 0 % | 0,8 s |
| **Prompt V2, test** | 17 | **88 % (15/17)** | **82 % (14/17)** | 0 % | 0,8 s |

Maßgeblich sind die **test**-Zeilen: Diese 17 Fragen wurden beim Verbessern des Prompts nicht angesehen.

- Auf den test-Fragen bleibt **Ergebnis korrekt bei 88 %**. V2 behebt einen Fehler, bringt aber
  einen neuen mit (siehe unten).
- Der **exakte Treffer steigt von 65 % auf 82 %**. V2 liefert also öfter genau den gemeinten Filter,
  und das sieht der Nutzer in den Filter-Chips.
- Auf den dev-Fragen ist der Sprung größer (82 % → 97 %). Das liegt teilweise daran, dass der Prompt
  an genau diesen Fragen verbessert wurde, und zeigt, warum die zurückgehaltenen Fragen nötig sind.
- Keine einzige Frage fiel wegen Zeitüberschreitung oder unlesbarer Antwort auf die Stichwortsuche
  zurück. Alle Unsinn- und Injection-Fragen ergaben einen leeren Filter (5 von 5).

Die ausführlichen Berichte mit allen Fragen und Antworten liegen in [results/](results/).

### Genauigkeit je Feld

Nur Fragen, bei denen die KI einen Filter geliefert hat (dev: 30, test: 15).

| Feld | V1 dev | V2 dev | V1 test | V2 test |
| --- | --- | --- | --- | --- |
| Kategorien | 67 % | 90 % | 73 % | 87 % |
| Empfänger | 100 % | 97 % | 100 % | 100 % |
| Datum von | 87 % | 100 % | 93 % | 87 % |
| Datum bis | 87 % | 100 % | 93 % | 93 % |
| Betrag min. | 97 % | 100 % | 100 % | 100 % |
| Betrag max. | 100 % | 100 % | 100 % | 100 % |
| Richtung | 97 % | 93 % | 93 % | 100 % |
| Auswertung | 93 % | 93 % | 93 % | 93 % |

Die größten Schwächen von V1 waren die Kategorien und die Datumsrechnung.

## Was gemessen wird

- **Ergebnis korrekt**: Der Filter des Modells findet genau dieselben Umsätze wie der erwartete Filter,
  auf den Testdaten zum „heute“ der Frage. Bei Unsinn-Fragen: Das Modell liefert keinen Filter.
- **Exakter Treffer**: Alle Felder stimmen überein, auch Richtung und Auswertung (Liste, Summe, Anzahl).
- **Fallback-Quote**: Anteil der Fragen, bei denen die Stichwortsuche einspringen musste (ohne Unsinn-Fragen).
- **Antwortzeit**: vom Absenden bis zum geprüften Filter, nach einem Aufwärmaufruf, der das Modell lädt.

Jede Frage läuft durch denselben Weg wie in der App (`SmartSearch` mit Zeitlimit, Validierung und
Fallback). Der erwartete Filter wird mit derselben Validierung geprüft wie die Modellantwort.

**Fragen**: 50 in [questions.json](questions.json), je 10 zu relativem Zeitraum, Kategorie und
Kombination, je 5 zu Betrag, Empfänger, Umgangssprache/Tippfehler sowie Unsinn/Injection. In jeder
Art ist ein Drittel als `test` zurückgehalten. Drei verschiedene „heute“-Daten (18.11.2026,
20.01.2026, 10.03.2026), damit auch Jahreswechsel vorkommen.

## Von V1 zu V2

Fehler von V1 auf den dev-Fragen und die Änderung in V2:

| Fehler von V1 | Beispiel | Änderung in V2 |
| --- | --- | --- |
| Zählt alle 10 Kategorien auf, wenn keine genannt ist | „Was habe ich letzten Monat ausgegeben?“ | Regel „nie alle Kategorien aufzählen“, Beispiele ohne Kategorie |
| „letzte Woche“ als die letzten 7 Tage | 11.11.–18.11. statt 09.11.–15.11. | Regel „Montag bis Sonntag der Vorwoche“ plus Beispiel |
| „letztes Jahr“ als die letzten 12 Monate | 11.03.2025–10.03.2026 | Regel „1. Januar bis 31. Dezember des Vorjahres“ plus Beispiel |
| Monat ohne Jahr im falschen Jahr, Kategorie aus dem Beispiel übernommen | „im Dezember“ am 10.03.2026 → Januar 2026, Lebensmittel | Regel „liegt der Monat nach dem aktuellen, ist er im Vorjahr“ plus Beispiel |
| Erfindet Zeitraum oder Kategorie | „insgesamt für Miete“ → dieses Jahr; „Ausgaben über 100 Euro“ → Sonstiges | Regel „insgesamt ist kein Zeitraum“, Regeln je Feld |
| „essen gehen“ als Lebensmittel | „wieviel hab ich fürs essen gehen verballert“ | Bedeutung jeder Kategorie im Prompt |
| „Was habe ich bezahlt“ als Liste statt Summe | „Was habe ich … in der Apotheke am Markt bezahlt?“ | Auswertungsregel erweitert |

V2 wurde in zwei Runden auf den dev-Fragen entwickelt. Nach Runde 1 (94 % korrekt,
[Bericht](results/v2-dev-runde1.md)) hatte V2 zwei neue Fehler: „im Sommer“ fiel weg, und weil
„Apotheke“ als Beispiel für SONSTIGES im Prompt stand, wurde aus dem Empfänger „Apotheke am Markt“
eine Kategorie. Runde 2 ergänzte Jahreszeiten und die Regel „ein Geschäftsname ist ein Empfänger“.
Danach wurde nicht weiter angepasst, sondern einmal auf den test-Fragen gemessen.

## Typische Fehlerfälle von V2 (test)

1. **„Lebensmitteleinkäufe über 80 Euro im zweiten Quartal“**: Das Modell liefert Juli bis September
   (das dritte Quartal) statt April bis Juni. Quartale stehen nicht im Prompt; V1 macht denselben Fehler.
2. **„Welche Abbuchungen der Sicherfeld Versicherung gab es seit Mai?“**: V1 rechnet „seit Mai“
   richtig, V2 liefert „seit 18.10.“. Die neuen Datumsregeln haben hier geschadet, ein Rückschritt
   gegenüber V1.
3. **„Wie oft war ich im Kino Lichtspielhaus?“**: Das Modell ergänzt zum Empfänger die Kategorie
   FREIZEIT. Das Ergebnis stimmt trotzdem, weil das Kino in dieser Kategorie liegt, ist aber nicht exakt.
   Trotz der Regel bleibt das der häufigste Formfehler.

Behoben hat V2 unter anderem „Zeig mir alle Einkäufe im Supermarkt“: V1 wählte Shopping, V2 Lebensmittel.

## Grenzen

- **Kleine Stichprobe**: Bei 17 test-Fragen ist eine Frage knapp 6 Prozentpunkte. Der Unterschied
  zwischen V1 und V2 bei „Ergebnis korrekt“ ist null, beim exakten Treffer sind es drei Fragen.
- **Nicht völlig blind**: Fragen und Prompt stammen vom selben Autor. Formulierungen, die nur in
  test-Fragen vorkommen (z. B. „Supermarkt“, „Quartal“, „seit Mai“), wurden bewusst nicht in den
  Prompt aufgenommen; ganz ausschließen lässt sich eine Beeinflussung trotzdem nicht.
- **Ein Modell, eine Maschine**: Nur `qwen3.5:4b`, Antwortzeiten auf dem Entwicklungsrechner mit
  Grafikkarte. Auf reiner CPU ist mit deutlich längeren Zeiten zu rechnen.
- **Wiederholbarkeit**: Mit Temperatur 0 lieferte eine Wiederholung von V2/test dieselben Ergebnisse,
  nur die Zeiten schwankten leicht. Garantiert ist das nicht, z. B. bei einer anderen Ollama-Version.

## Selbst messen

Voraussetzung: Ollama läuft und das Modell ist geladen (siehe README).

```shell
./gradlew evaluate --args="--prompt V1 --split dev"     # Prompt V1 auf den dev-Fragen
./gradlew evaluate --args="--prompt V2 --split test"    # Prompt V2 auf den zurückgehaltenen Fragen
./gradlew evaluate --args="--prompt V2 --split alle --model anderes-modell"
```

Der Bericht landet in `eval/results/<prompt>-<split>.md`. Die Evaluation ist ein eigenes Gradle-Source-Set
(`src/eval/kotlin`), gehört nicht zur ausgelieferten App und läuft nicht im normalen Build, weil sie
ein Modell braucht. Die Bewertungslogik selbst ist mit Unit-Tests abgedeckt (`src/test/kotlin/.../eval`).
