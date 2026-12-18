# 01 · Match-Framework

**Ziel:** Ein Paper-Server kann mehrere Matches eines Spiels gleichzeitig verwalten, sauber getrennt und für Spieler unsichtbar.

**Branch:** `ws/match-framework` · **Hängt ab von:** 00 · **Danach möglich:** 04–08

## Gehört dir

- `CrimxPaper/src/main/java/de/fel1x/teamcrimx/crimxpaper/game/**` (neu: `game/match/**`)
- `CrimxPaper/src/main/java/de/fel1x/teamcrimx/crimxpaper/world/SlimeMaps.java`
- `CrimxPaper/src/main/resources/config.yml` (Abschnitt `matches:`)

## Nicht anfassen

`CrimxAPI` (Vertrag, Koordinator), Spielmodule, `CrimxLobby`, Cloud.

## Aufgaben

1. **`GameMatch`, `MatchManager`, `MatchTasks`, `MatchContext`** wie im Vertrag.
   - Index Spieler → Match und Welt → Match, damit `byPlayer`/`byWorld` O(1) sind.
   - `MatchTasks`: Wrapper um den Scheduler, merkt sich alle Tasks, `cancelAll()` beim Schließen.
2. **Login und Zuweisung**
   - `AsyncPlayerPreLoginEvent`: `assignments().take(uuid, server)` (blockiert, also hier richtig), Ergebnis zwischenspeichern.
   - `PlayerSpawnLocationEvent`: Spawn im Ziel-Match setzen, damit der Spieler nie in der Hauptwelt auftaucht.
   - `PlayerJoinEvent`: `onJoin`. Ohne Zuweisung: Rejoin (Spieler war im laufenden Match und `canRejoin`), sonst `findOpen`, sonst zurück in die Lobby.
   - Server-Nachricht `match-assign` (siehe Vertrag) für Spieler, die schon auf dem Server sind → `move`.
3. **Unsichtbarkeit (`MatchVisibility`)**
   - Beim Betreten/Wechseln: `hidePlayer`/`showPlayer` gegenüber allen Spielern fremder Matches (beide Richtungen).
   - Join- und Quit-Meldungen der Bukkit-Events auf `null`, eigene Meldung an das Audience des Matches.
   - Tab-Liste: entsteht durch `hidePlayer` automatisch; Header/Footer pro Match über `GameSidebars`.
4. **Welten (`MatchWorlds`)**
   - `SlimeMaps#loadCopy(mapName, worldName)`: einmal lesen (Cache der `SlimeWorld` pro Map), `clone(worldName)`, laden. Asynchron lesen, auf dem Main-Thread laden.
   - Wartelobby als Slime-Welt (Bucket pro Spiel, z. B. `bedwars_lobby`): Import-Befehl im Setup-Modus des Spiels (Paket 04 ff. hängen den Befehl ein, das Framework liefert die Logik).
   - Beim Schließen: Spieler raus, Welten ohne Speichern entladen.
5. **Bausteine umstellen** (Tabelle im Vertrag): `EndingTimer`, `GameTimer`, `GameChatListener`, `MapVote`/`Voting`, `WaitingLobby`, `IdleShutdown`, `PartyTeams`. Jeweils abwärtskompatibel, ForceItemBattle und die noch nicht umgebauten Spiele müssen unverändert bauen und laufen.
6. **Veröffentlichen (`MatchPublisher`)**: bei jeder Änderung (gedrosselt auf 1/s) `network.publishMatches(...)` und `match-capacity` im Server-State. Async, nie auf dem Main-Thread.
7. **Leistung und Lebensdauer**
   - `capacity()` = `max - matches`, 0 bei TPS unter `min-tps` (Mittel über 1 min) oder im Drain.
   - Drain: nach `recycle-after` Matches oder `recycle-hours`; Befehl `/match drain` (Permission `crimxapi.match.admin`).
   - `/match max <n>` (Obergrenze zur Laufzeit), `/match list` (Matches mit Status, Spielern, Welt), `/match tp <id>` für Admins (unsichtbar zuschauen).
8. **Zuschauer**: `MatchRole.SPECTATE` → Spectator-Modus in der Map des Matches, im Chat nur andere Zuschauer (wie heute).

## Fertig, wenn

- `./gradlew build` grün, alle Spiele bauen unverändert.
- Ein kleines Test-Match (`/match debug create`) lässt sich anlegen, betreten, schließen; nur Code, Testen macht Felix.
- Abschnitt „Match-System“ in `CLAUDE.md` (Regeln für Spielcode) und `matches:` in `docs/SETUP.md` beschrieben.

## Startprompt

```
Lies CLAUDE.md, docs/roadmap/README.md, docs/roadmap/00-contract.md und docs/roadmap/01-match-framework.md.
Setze Paket 01 um. Halte dich an „Gehört dir“ und „Nicht anfassen“. Committe nach jedem Schritt.
Am Ende: kurzer Bericht mit Stand, offenen Punkten und Wünschen an den Vertrag.
```
