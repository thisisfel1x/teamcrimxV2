# Roadmap: Match-System und eigenes Cloud-System

Branch `feat/new-cloud-system`, abgezweigt von `feature/game-framework`.
Wird das hier nicht fertig, bleibt `feature/game-framework` der lauffähige CloudNet-Stand.

## Ziele

1. **Mehrere Runden (Matches) pro Spielserver** für BedWars, Keksturm (Cookies), MlgWars, Bingo und FloorIsLava.
   Spieler merken nichts davon: Jedes Match wirkt wie ein eigener Server (`BedWars-12`).
2. **FloorIsLava neu schreiben** auf `crimxpaper.game`, direkt als Match-Spiel.
3. **CloudNet ablösen** durch ein schlankes eigenes System (Controller, Velocity-Plugin, neue `NetworkBridge`).
4. Arbeit so schneiden, dass **mehrere Claude-Code-Sessions** sie in eigenen Worktrees erledigen können.

Nicht Teil davon: ForceItemBattle (siehe unten), CaptureTheFlag, Web-Dashboard, CI/CD. Diese kommen danach.

## Arbeitspakete

| Nr. | Paket | Datei | Hängt ab von | Umfang (grob) |
|---|---|---|---|---|
| 00 | Vertrag: Interfaces, Records, Collections | [00-contract.md](00-contract.md) | – | klein, aber zuerst |
| 01 | Match-Framework in `crimxpaper.game.match` | [01-match-framework.md](01-match-framework.md) | 00 | groß |
| 02 | Netzwerk und Lobby (Queue, Menüs, Freunde, Party, JoinMe) | [02-network-lobby.md](02-network-lobby.md) | 00 | mittel |
| 03 | Eigenes Cloud-System | [03-cloud.md](03-cloud.md) | 00 | sehr groß |
| 04 | BedWars auf Matches (Pilot) | [04-bedwars.md](04-bedwars.md) | 01 | mittel |
| 05 | Keksturm auf Matches | [05-keksturm.md](05-keksturm.md) | 04 getestet | groß |
| 06 | MlgWars auf Matches | [06-mlgwars.md](06-mlgwars.md) | 04 getestet | groß |
| 07 | Bingo auf Matches | [07-bingo.md](07-bingo.md) | 04 getestet | mittel |
| 08 | FloorIsLava neu | [08-floorislava.md](08-floorislava.md) | 01, Spielregeln geklärt | mittel |

Wie die Sessions zusammenarbeiten, steht in [WORKFLOW.md](WORKFLOW.md).

## Reihenfolge (Wellen)

```
Welle 0  [00 Vertrag]                                   Koordinator, allein
            │
Welle 1  [01 Framework]   [02 Netzwerk/Lobby]   [03 Cloud]      parallel möglich
            │                    │
Welle 2  [04 BedWars-Pilot] ─────┘                              danach testest du
            │
Welle 3  [05 Keksturm] [06 MlgWars] [07 Bingo] [08 FloorIsLava] parallel möglich
            │
Welle 4  Zusammenführen, CloudNet-Bridge entfernen (nur wenn 03 läuft), Doku
```

- **Matches und Cloud sind unabhängig.** Matches werden über die `NetworkBridge` veröffentlicht. Die `CloudNetBridge` bekommt dieselben Methoden (Matches als Service-Property). Das Match-System läuft also auch auf CloudNet. Fertig zuerst: Matches, weil sie Ressourcen sparen, egal welche Cloud.
- **BedWars ist der Pilot.** Fehler im Framework sollen einmal auffallen, nicht fünfmal. Welle 3 startet erst, wenn du BedWars mit mehreren Matches getestet hast.
- **03 Cloud** hat keine Abhängigkeit zu den Spielen und kann jederzeit laufen.

## Entscheidungen (Standardwerte, bitte bestätigen oder ändern)

| Nr. | Frage | Standard im Plan |
|---|---|---|
| D1 | Matches pro Server | Obergrenze pro Spiel in der Config (`matches.max`), dazu keine neuen Matches unter `matches.min-tps` (18). Startwerte: BedWars 6, Keksturm 4, MlgWars 4, Bingo 2, FloorIsLava 4 |
| D2 | Virtuelle Servernamen | ja: `<Task>-<n>`, `n` aus einem Zähler in MongoDB (`counters`) |
| D3 | Server recyceln | Drain nach `matches.recycle-after` Matches (50) oder `matches.recycle-hours` (12), außerdem per Befehl für Deploys |
| D4 | Reihenfolge | BedWars als Pilot, dann der Rest |
| D5 | Wartelobby pro Match | eigene Kopie als Slime-Welt (sonst sind Partikel und Sounds anderer Matches sichtbar). Alle Match-Spiele laufen deshalb auf AdvancedSlimePaper, auch Bingo und FloorIsLava |
| D6 | Cloud: Container oder Prozesse | normale Prozesse, kein Docker |
| D7 | Cloud: Kommunikation | Controller als Knoten: Server und Proxy verbinden sich per WebSocket, kein Redis |
| D8 | Cloud: Maschinen | genau ein Root-Server |
| D9 | ForceItemBattle | bleibt bei einer Runde pro Server (eigene Hauptwelt mit Nether/End, Biom-Datapack gilt global) |
| D10 | FloorIsLava-Regeln | **offen**, Fragen in [08-floorislava.md](08-floorislava.md) |

## Regeln für alle Pakete

- Es gelten `CLAUDE.md` und der Vertrag aus `00-contract.md`. Den Vertrag ändert nur der Koordinator.
- **Kein `Bukkit.broadcast`, kein `Bukkit.getOnlinePlayers()`, kein `Bukkit.getWorlds().getFirst()` im Spielcode von Match-Spielen.** Immer `match.audience()`, `match.players()` und die Welten des Matches.
- Listener gibt es einmal pro Spiel, nicht pro Match. Sie finden ihr Match über `MatchManager#byPlayer`, `#byWorld` oder `#byEntity`.
- Tasks eines Matches laufen über `match.tasks()` und enden automatisch mit dem Match.
- Jedes Paket endet mit grünem `./gradlew build`, aktualisierter `CLAUDE.md`/`SETUP.md` (nur eigener Abschnitt) und Commits im üblichen Format.

## Ausgangslage (gemessen beim Anlegen des Branches)

| Modul | Zeilen | `broadcast` | `getOnlinePlayers` | Hauptwelt | `getGame()`/`getData()` |
|---|---|---|---|---|---|
| BedWars | 5.000 | 12 | 8 | 1 | 38 |
| Keksturm | 8.550 | 15 | 7 | 1 | 51 |
| MlgWars | 8.250 | 14 | 9 | 0 | 62 |
| Bingo | 4.000 | 10 | 9 | 0 | 30 |
| FloorIsLava2 (alt, 1.19) | 2.700 | 12 | 11 | 3 | 35 |
| `crimxpaper.game` | – | 3 | 5 | 0 | – |
