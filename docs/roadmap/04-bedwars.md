# 04 · BedWars auf Matches (Pilot)

**Ziel:** Ein BedWars-Server spielt bis zu `matches.max` Runden gleichzeitig, auch mit verschiedenen Modi und Maps.

**Branch:** `ws/bedwars` · **Hängt ab von:** 01 (gemergt) · **Danach:** Felix testet, erst dann Welle 3

## Gehört dir

`BedWars/**`

## Nicht anfassen

`CrimxPaper`, `CrimxAPI`, andere Spiele. Fehlt etwas im Framework: im Bericht als Wunsch notieren, nicht selbst einbauen.

## Aufgaben

1. **`BedWarsMatch extends GameMatch`** übernimmt den Rundenzustand: `BedWarsGame`, Teams, Spieler, Spawner, gesetzte Blöcke, Timer, Map-Voting, Forcemap, `TeamTabList`, Sidebars.
   `BedWars` (Plugin) hält nur noch `MatchManager<BedWarsMatch>`, Configs, `ShopCatalog`, Repositories und Stats.
2. **Modus pro Match** statt pro Server: `MatchSpec#variant` (`bedwars-8x1` …) → `GameMode`. Die Start-Property `mode` legt nur noch das erste Match fest.
3. **Listener umstellen:** jedes Event findet sein Match (`byPlayer`, `byWorld`, `byEntity`) und gibt es weiter; ohne Match: Event abbrechen bzw. ignorieren. Die 12 `broadcast` und 8 `getOnlinePlayers` gehen an das Match.
4. **Spawner** (`SpawnerTask`) einer pro Match über `match.tasks()`. Keine globalen Item- oder Entity-Schleifen über alle Welten.
5. **Specials** (TNT-Schaf, Rettungsplattform, Warp-Pulver, …): Entities und Blöcke gehören zur Welt des Matches; Aufräumen mit dem Match.
6. **Ende:** Coins und Stats wie heute, danach `EndingTimer` für Matches → Spieler in die Lobby, Match zu. Der Server bleibt.
7. **Rejoin:** `canRejoin` = Team hat noch ein Bett und Spieler war im Match.
8. **Wartelobby:** Import-Befehl `/bw setup lobby import <ordner>` (Framework-Logik), Positionen im Setup wie bisher.
9. **Setup-Server** bleibt eine Runde pro Server ohne Matches (`SetupManager` unverändert bis auf die Hauptwelt-Stelle).
10. `config.yml`: Abschnitt `matches:` (`max: 4`, `min-tps`, `recycle-after`, `recycle-hours`).

## Fertig, wenn

- `./gradlew build` grün, kein `Bukkit.broadcast`/`getOnlinePlayers` mehr außerhalb von Setup und Plugin-Start.
- `CLAUDE.md` (Abschnitt BedWars) und `docs/SETUP.md` (BedWars) aktualisiert.
- Testliste für Felix im Bericht: zwei Matches gleichzeitig, verschiedene Modi, Party, Rejoin, Zuschauen, Forcemap, Voting, Drain.

## Startprompt

```
Lies CLAUDE.md, docs/roadmap/README.md, docs/roadmap/00-contract.md und docs/roadmap/04-bedwars.md.
Setze Paket 04 um. Halte dich an „Gehört dir“ und „Nicht anfassen“. Committe nach jedem Schritt.
Am Ende: kurzer Bericht mit Stand, Testliste, offenen Punkten und Wünschen an das Framework.
```
