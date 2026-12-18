# 06 · MlgWars auf Matches

**Ziel:** mehrere MlgWars-Runden pro Server, nach dem Muster aus Paket 04.

**Branch:** `ws/mlgwars` · **Hängt ab von:** 04 getestet und gemergt

## Gehört dir

`MlgWars/**`

## Nicht anfassen

`CrimxPaper`, `CrimxAPI`, andere Spiele.

## Besonderheiten

- MlgWars ist der älteste Code: 62 Zugriffe auf `getData()`, 15 statische `getInstance()`-Stellen, Zustand verteilt auf `Data`, `GamePlayer` und Timer-Klassen. **Erst aufräumen, dann umbauen:** `Data` wird zu `MlgWarsMatch`, statische Zugriffe auf das Plugin werden zu Zugriffen auf das Match.
- **Kits** (20 Stück, `kit/rework`): Effekte und Tasks pro Spieler laufen über `match.tasks()`; Kits dürfen keine globalen Listen halten.
- **LibsDisguises** (Disguise-Kits): Disguises sind für alle Spieler sichtbar, die den Spieler sehen. Durch `hidePlayer` zwischen Matches ist das unkritisch. Prüfen, dass Disguises beim Match-Ende entfernt werden.
- **FastAsyncWorldEdit** (`TrapperKit`, `MlgWars.java`): Operationen auf die Welt des Matches beschränken.
- **ChestFiller** pro Match, nicht pro Server.
- **Spielmodi unter `gametype`** und Turniermodus (`mlgwars_tournament`) pro Match.
- Map-Voting (gleiche Teamgröße) und Forcemap pro Match.

## Aufgaben

1. Aufräumen: statische Zugriffe und `Data` in Richtung `MlgWarsMatch` (eigene Commits, Verhalten unverändert).
2. `MlgWarsMatch extends GameMatch`, Listener umstellen (14 `broadcast`, 9 `getOnlinePlayers`).
3. Größe pro Match aus `MatchSpec#variant`.
4. Rejoin: MlgWars hat keinen (wer stirbt, schaut zu) → `canRejoin` nur für Zuschauer-Rückkehr.
5. `config.yml`: `matches:` mit `max: 4`.

## Fertig, wenn

- `./gradlew build` grün, `CLAUDE.md`/`docs/SETUP.md` (MlgWars) aktualisiert, Testliste (inkl. jedes Kits mit Sonderverhalten) im Bericht.

## Startprompt

```
Lies CLAUDE.md, docs/roadmap/README.md, docs/roadmap/00-contract.md und docs/roadmap/06-mlgwars.md.
Setze Paket 06 um. Halte dich an „Gehört dir“ und „Nicht anfassen“. Committe nach jedem Schritt.
Am Ende: kurzer Bericht mit Stand, Testliste, offenen Punkten und Wünschen an das Framework.
```
