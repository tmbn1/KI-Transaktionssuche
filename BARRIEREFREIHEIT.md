# Barrierefreiheit

Was die App für Screenreader- und Tastaturnutzer tut, was automatisch getestet ist und was von Hand
mit einem Screenreader geprüft werden muss.

## Bedienung per Tastatur

| Taste | Wirkung |
| --- | --- |
| Tab / Shift+Tab | Nächstes / vorheriges Element: Suchfeld, Suchen-Knopf, Filter-Chips, Umsätze |
| Enter | Im Suchfeld: suchen. Auf Knopf oder Chip: auslösen (Chip entfernt den Filter) |
| Pfeil hoch / runter | In der Umsatzliste: vorheriger / nächster Umsatz |
| Esc | Im Suchfeld: Suche leeren und alle Umsätze zeigen. Sonst: zurück ins Suchfeld |
| Strg+F (macOS: Cmd+F) | Fokus ins Suchfeld, von überall |
| Strg+Plus / Strg+Minus / Strg+0 | Schrift größer / kleiner / Standard (85 % bis 200 %) |

Der Tastaturfokus ist immer an einem blauen Rahmen zu erkennen.

## Was die App umsetzt

- **Umsatzzeile als ein Element:** Für den Screenreader ist jede Zeile ein Satz, z. B. „12. Oktober
  2026, Frischmarkt Nord, Lebensmittel, minus 23,40 Euro“, statt vier Einzeltexte. NVDA liest ihn
  bisher nicht vor (siehe Bekannte Grenzen).
- **Sprechende Namen:** Filter-Chips heißen „Filter Lebensmittel entfernen“, das ✕ wird nicht
  vorgelesen. Der Ladebalken heißt „Suche läuft“.
- **Bedeutung nie nur über Farbe:** Ausgaben sind rot und haben ein Minuszeichen.
- **Kontrast:** Alle Text-/Hintergrund-Paare erreichen mindestens 4,5 : 1, der Fokusrahmen 3 : 1
  (WCAG 2, Stufe AA). Das prüft ein Unit-Test mit der WCAG-Formel.
- **Große Schrift:** Strg+Plus bis 200 %. Bei wenig Platz stellt die App auf ein einspaltiges Layout um:
  Datum und Betrag oben, Empfänger darunter, der Suchen-Knopf unter dem Feld. Die Grenze wächst mit
  der Schriftgröße, Beträge werden nie abgeschnitten.
- **Schmales Fenster:** Mindestbreite 420 Pixel, darunter wird die Liste unbrauchbar.

## Automatisch getestet

`./gradlew build` prüft ohne Screenreader und ohne sichtbares Fenster
(`src/test/kotlin/.../ui/SearchScreenUiTest.kt` und `AccessibilityTest.kt`):

- Satz für den Screenreader (Ausgabe, Eingang, Monatsnamen) und dass die Einzeltexte der Zeile
  nicht zusätzlich im Semantics-Baum stehen
- Fokus beim Start im Suchfeld, Strg+F, Esc, Pfeiltasten, Enter auf einem Chip
- Name von Chip und Ladebalken, ✕ unsichtbar
- Kontrastverhältnisse aller verwendeten Farbpaare
- Schriftgröße per Tastatur, Umschalten auf das kompakte Layout, Fokus bleibt dabei erhalten

Ein Test im Semantics-Baum zeigt, was Compose an den Screenreader weitergibt, aber nicht, wie ein
bestimmter Screenreader es vorliest. Deshalb zusätzlich der Test von Hand.

## Test von Hand mit NVDA (Windows)

### Einrichtung

1. [NVDA](https://www.nvaccess.org) installieren.
2. Java Access Bridge einschalten, mit dem JDK, mit dem die App läuft:
   ```powershell
   & "$env:JAVA_HOME\bin\jabswitch.exe" -enable
   ```
   Ist `JAVA_HOME` nicht gesetzt, liegt `jabswitch.exe` im `bin`-Ordner des JDK 21
   (`(Get-Command java).Source` zeigt, wo).
3. NVDA neu starten, dann die App mit `.\gradlew.bat run` starten.

Unter macOS: VoiceOver mit Cmd+F5 einschalten; eine Einrichtung wie die Access Bridge ist nicht nötig.

### Checkliste

Ergebnis eintragen: ✅ wie erwartet, ⚠️ mit Einschränkung, ❌ geht nicht. Bei ⚠️ und ❌ kurz notieren, was passiert.

| # | Schritt | Erwartet | Ergebnis |
| --- | --- | --- | --- |
| 1 | App starten | NVDA nennt das Fenster „KI-Transaktionssuche“ und das Eingabefeld „Frage oder Stichwort“ | ✅ |
| 2 | Tab | „Suchen, Schalter“ | ✅ |
| 3 | Tab | Erster Umsatz als ganzer Satz, z. B. „27. November 2026, Bäckerei Goldkruste, Lebensmittel, minus 71,56 Euro“ | ❌ NVDA bleibt still |
| 4 | Pfeil runter, Pfeil hoch | Nächster bzw. vorheriger Umsatz wird vorgelesen | ❌ NVDA bleibt still |
| 5 | Esc | Fokus zurück im Suchfeld | ✅ |
| 6 | „Lebensmittel im Oktober“ tippen, Enter | Während der Suche „Suche läuft“ (falls NVDA es ansagt), danach Chips | ⚠️ „Suche läuft“ wird nicht angesagt |
| 7 | Tab bis zum ersten Chip | „Filter Lebensmittel entfernen, Schalter“, kein „Multiplikationszeichen“ | ✅ |
| 8 | Enter auf dem Chip | Chip verschwindet, Fokus im Suchfeld, die Liste zeigt wieder mehr Umsätze | ✅ |
| 9 | Mit Tab in die Liste, dann Strg+F | Fokus springt ins Suchfeld | ✅ |
| 10 | Esc im Suchfeld | Feld leer, alle Umsätze sichtbar | ✅ |
| 11 | Ohne Screenreader: Strg+Plus bis 200 % | Alles lesbar, nichts abgeschnitten, einspaltiges Layout | ✅ |
| 12 | Ohne Screenreader: Fenster so schmal wie möglich | Einspaltiges Layout, Beträge vollständig sichtbar | ✅ |
| 13 | Ohne Maus, nur Tastatur: eine Frage stellen, einen Filter entfernen, Suche leeren | Alles erreichbar, Fokus immer sichtbar | ✅ |

Getestet am 02.12.2026 mit NVDA 2026.3.2 / Windows 11 Home 25H2 (Build 26200)

## Bekannte Grenzen

Beim Test mit NVDA aufgefallen (Schritte 3, 4 und 6 der Checkliste):

- **Umsatzzeilen werden nicht vorgelesen.** Mit Tab oder den Pfeiltasten bekommt die Zeile den Fokus,
  NVDA bleibt aber still. Im Semantics-Baum von Compose steht der Satz (das prüft der UI-Test), er kommt
  über die Java Access Bridge aber nicht bei NVDA an. Die Ursache ist noch nicht geklärt.
- **„Suche läuft“ wird nicht angesagt.** Der Ladebalken hat den Namen, NVDA meldet ihn aber nicht von
  selbst, weil er keinen Fokus bekommt.

Geprüft in den Quellen von Compose for Desktop 1.12.2:

- **Ergebnis wird nach der Suche nicht automatisch angesagt.** Compose gibt „Live Regions“ auf dem
  Desktop nicht an den Screenreader weiter. Wer die Summe hören will, muss zur Ergebniszeile navigieren.
  Möglicher nächster Schritt: nach der Suche den Fokus auf die Ergebniszeile setzen.
- **Überschriften** werden nicht als solche gemeldet, die Navigation per „Nächste Überschrift“ fehlt.
- **Textgröße des Betriebssystems** wird nicht übernommen (`fontScale` ist fest 1). Deshalb Strg+Plus in der App.
- **Dunkler Modus und Windows-Kontrastdesigns** werden nicht unterstützt, die App ist immer hell.
