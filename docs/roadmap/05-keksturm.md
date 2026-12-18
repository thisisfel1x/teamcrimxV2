# 05 · Keksturm (Cookies) auf Matches

**Ziel:** wie BedWars, nach dem Muster aus Paket 04.

**Branch:** `ws/keksturm` · **Hängt ab von:** 04 getestet und gemergt

## Gehört dir

`Keksturm/**`

## Nicht anfassen

`CrimxPaper`, `CrimxAPI`, andere Spiele.

## Aufgaben

1. **Zuerst `BedWars` lesen** (`BedWarsMatch`, Listener-Muster) und genauso vorgehen.
2. **`KtMatch extends GameMatch`**: `KtGame`, Teams mit Teamkonto und Upgrades, `Tower`/`TowerBuilder`, Maschinen, Fallen, Minen, Cookie-Blöcke, `CookieRain`, `ProgressTracker`, `LobbyTips`, Map-Voting, Forcemap.
3. **`GameLoop`** einer pro Match über `match.tasks()`, nicht ein globaler Tick über alle Matches mit Sonderfällen.
4. **Shops:** NPCs (Händler, Hexe, Bankier, Baumeister, Lehrling) gehören zur Welt des Matches. GUIs sind pro Spieler gecacht, das bleibt; der Cache wird beim Verlassen des Matches geleert.
5. **Maschinen-Strukturen** (`keksturm_machines`) bleiben ein gemeinsamer Cache für alle Matches.
6. 15 `broadcast` und 7 `getOnlinePlayers` an das Match; die Hauptwelt-Stelle im `SetupManager` bleibt (Setup-Server).
7. **Variante pro Match** aus `MatchSpec#variant` (`keksturm-6x1` …).
8. **Rejoin:** `KtPlayer` per UUID gibt es schon; `canRejoin` = Spieler war im Match und das Match läuft.
9. `config.yml`: `matches:` mit `max: 4`.

## Fertig, wenn

- `./gradlew build` grün, `CLAUDE.md`/`docs/SETUP.md` (Keksturm) aktualisiert, Testliste im Bericht.

## Startprompt

```
Lies CLAUDE.md, docs/roadmap/README.md, docs/roadmap/00-contract.md und docs/roadmap/05-keksturm.md.
Setze Paket 05 um. Halte dich an „Gehört dir“ und „Nicht anfassen“. Committe nach jedem Schritt.
Am Ende: kurzer Bericht mit Stand, Testliste, offenen Punkten und Wünschen an das Framework.
```
