# 07 · Bingo auf Matches

**Ziel:** mehrere Bingo-Runden pro Server, jede mit eigener generierter Welt.

**Branch:** `ws/bingo` · **Hängt ab von:** 04 getestet und gemergt

## Gehört dir

`Bingo/**`

## Nicht anfassen

`CrimxPaper`, `CrimxAPI`, andere Spiele.

## Besonderheiten

- **Weltgenerierung ist teuer.** Jedes Match erzeugt und vorgeneriert seine eigene Welt (`GameWorld#createAndPregenerate`). Deshalb `matches.max: 2` und während einer Vorgenerierung keine zweite starten (Warteschlange im Plugin, Match bleibt `LOADING`).
- **Weltnamen pro Match** (`bingo_<matchId>`), Ordner nach dem Match löschen (heute macht das `deleteOldWorld` beim Start).
- **Läuft künftig auf AdvancedSlimePaper** (Entscheidung D5: Wartelobby als Slime-Kopie). Die Spielwelt bleibt eine normale Welt.
- `ScaledBiomeProvider` gilt pro Welt, das passt.
- Karte als Minecraft-Map (`CardMaps`, `CardRenderer`): Map-IDs pro Match, beim Schließen freigeben bzw. wiederverwenden.
- `ItemTracker` prüft Inventare: nur die Spieler des Matches.
- Schwierigkeits-Voting, Einstellungen und Szenarien pro Match.

## Aufgaben

1. `BingoMatch extends GameMatch` (`BingoGame`, Teams, Karte, Timer, Settings, Szenarien).
2. Listener umstellen (10 `broadcast`, 9 `getOnlinePlayers`).
3. Größe pro Match aus `MatchSpec#variant` (`bingo-4x1` …).
4. Rejoin: Spieler war im Match und das Match läuft.
5. `config.yml`: `matches:` mit `max: 2`.

## Fertig, wenn

- `./gradlew build` grün, `CLAUDE.md`/`docs/SETUP.md` (Bingo, inkl. Wechsel auf AdvancedSlimePaper) aktualisiert, Testliste im Bericht.

## Startprompt

```
Lies CLAUDE.md, docs/roadmap/README.md, docs/roadmap/00-contract.md und docs/roadmap/07-bingo.md.
Setze Paket 07 um. Halte dich an „Gehört dir“ und „Nicht anfassen“. Committe nach jedem Schritt.
Am Ende: kurzer Bericht mit Stand, Testliste, offenen Punkten und Wünschen an das Framework.
```
