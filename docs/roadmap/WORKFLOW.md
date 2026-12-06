# Arbeiten mit mehreren Claude-Code-Sessions

## Rollen

| Rolle | Wo | Aufgabe |
|---|---|---|
| **Koordinator** | Hauptordner `teamcrimxV2/`, Branch `feat/new-cloud-system` | Vertrag (00), Merges, Konflikte lösen, Vertrag nachziehen, Doku zusammenführen |
| **Paket-Session** | eigener Worktree `../teamcrimxV2-<paket>/`, Branch `ws/<paket>` | genau ein Paket aus `docs/roadmap/0X-*.md` |
| **Review** | Subagent `ws-reviewer` (Sonnet) aus der Koordinator-Session | prüft einen Paket-Branch gegen seinen Auftrag, bevor er gemergt wird |
| **Felix** | – | Fragen beantworten, testen, Merge freigeben |

## Ablauf pro Paket

1. **Worktree anlegen** (im Hauptordner):
   ```bash
   scripts/worktree.sh bedwars          # legt ../teamcrimxV2-bedwars auf Branch ws/bedwars an
   ```
2. **Session starten:** `cd ../teamcrimxV2-bedwars && claude`, dann den **Startprompt** aus dem Auftrag einfügen.
3. Die Session arbeitet, baut (`./gradlew build`) und committet auf `ws/<paket>`. Sie pusht nicht.
4. **Review:** In der Koordinator-Session: „Prüfe ws/bedwars mit dem ws-reviewer gegen docs/roadmap/04-bedwars.md“.
5. **Merge** durch den Koordinator nach `feat/new-cloud-system` (`git merge --no-ff ws/bedwars`), dann `./gradlew build`.
6. **Testen** durch Felix, Fehler als neue Session im selben Worktree beheben.
7. **Aufräumen:** `git worktree remove ../teamcrimxV2-bedwars`, Branch löschen.

## Regeln, damit sich Sessions nicht in die Quere kommen

- **Jede Session ändert nur die Dateien unter „Gehört dir“.** Gemeinsame Dateien (`CLAUDE.md`, `SETUP.md`, `settings.gradle.kts`, `libs.versions.toml`) nur im eigenen Abschnitt bzw. nur neue Zeilen; Konflikte löst der Koordinator.
- **Der Vertrag (00) ist eingefroren.** Wünsche stehen im Abschlussbericht, der Koordinator setzt sie um und mergt sie in alle laufenden Branches (`git merge feat/new-cloud-system`).
- Paket-Branches holen sich neue Stände nur per Merge vom Haupt-Branch, nie untereinander.
- Kein Paket läuft gegen echte Dienste (Server, MongoDB, Container); das bleibt bei Felix.
- Jede Session endet mit einem **Bericht**: was fertig ist, was offen ist, Testliste, Wünsche an Vertrag/Framework.

## Reicht der Claude Pro Plan?

**Ja, für den Plan als Ganzes, aber nicht für echtes paralleles Arbeiten.**

- Pro teilt sich ein Nutzungslimit zwischen claude.ai und Claude Code (Fenster über einige Stunden plus ein Wochenlimit). Mehrere Sessions gleichzeitig verbrauchen dasselbe Kontingent nur schneller; **insgesamt wird die Arbeit nicht billiger, sondern durch Koordination etwas teurer.**
- Auf Pro deshalb: **Wellen nacheinander statt nebeneinander.** Der Aufbau mit Worktrees, Aufträgen und Berichten lohnt sich trotzdem, weil jede Session mit wenig Kontext startet und jederzeit unterbrochen und fortgesetzt werden kann.
- Sparen: Opus für Vertrag, Framework und Cloud-Architektur; Sonnet (`/model`) für Umbauten nach Muster (Keksturm, MlgWars, Bingo nach BedWars) und für Reviews. Kurze Sessions pro Meilenstein statt einer Mammut-Session.
- Wenn das Warten auf das Limit stört: für die intensive Phase (Welle 1–3) einen Monat **Max** nehmen und danach wieder auf Pro zurück. Dann lohnen sich auch echte parallele Sessions.
- Den aktuellen Verbrauch zeigt `/usage` in Claude Code.

## Reihenfolge auf Pro (Vorschlag)

| Schritt | Session | Modell |
|---|---|---|
| 1 | 00 Vertrag (Koordinator) | Opus |
| 2 | 01 Framework (ggf. 2–3 Sessions) | Opus |
| 3 | 02 Netzwerk/Lobby | Sonnet |
| 4 | 04 BedWars-Pilot → **Test durch Felix** | Opus |
| 5 | Fixes Framework/BedWars | Opus |
| 6 | 05 Keksturm, 06 MlgWars, 07 Bingo (nacheinander) | Sonnet |
| 7 | 08 FloorIsLava (nach Antworten auf D10) | Sonnet |
| 8 | 03 Cloud, Meilenstein 1–5 (je eine Session) | Opus |
| 9 | Welle 4: Zusammenführen, CloudNet entfernen, Doku | Opus |

Die Cloud steht bewusst hinten: Das Match-System bringt sofort Ersparnis und läuft auch auf CloudNet.
Wer die Cloud zuerst will, tauscht Schritt 8 nach vorne; es gibt keine Abhängigkeit.
