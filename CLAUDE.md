# teamcrimxV2 – Leitfaden

Minecraft-Minigames-Netzwerk für **Paper 26.3** (Java 25) auf dem eigenen Cloud-System **CrimxCloud** (Branch `feat/crimx-cloud`; die anderen Branches laufen noch auf CloudNet 4.0.0-RC17), Daten in **MongoDB**, Ränge über **LuckPerms**.
Diese Datei beschreibt, wie das Projekt aufgebaut ist und wie hier Code geschrieben wird. Sie ist der Einstieg für jeden neuen Chat.

## Zusammenarbeit

- Claude schreibt Code und stellt sicher, dass `./gradlew build` sauber durchläuft. Mehr nicht.
- **Nicht** ausführen: Server, Datenbanken, Tests gegen echte Dienste, Container. Das Testen übernimmt Felix selbst.
- Committen nur auf Anfrage, pushen nur auf Anfrage.
- Commit-Nachrichten: `teamcrimxDE: <kurze Beschreibung>`, darunter Stichpunkte. Keine Co-Author-Zeile.
- Autor jedes Commits: `thisisfel1x <felixweber271@gmail.com>` (steht in der lokalen Git-Config des Repos).
- Bei Unklarheiten im Verhalten (Spielregeln, Texte, Balancing) nachfragen statt raten.

## Branches

| Branch | Inhalt |
|---|---|
| `dev/26.3` | Aktiver Stand: Paper 26.3, Gradle, CloudNet v4 |
| `dev/1.19` | Alter Stand (Maven, Paper 1.19, CloudNet v3), nur noch Referenz |
| `master` | Letzter Release des alten Stands |
| `feature/game-framework` | Letzter Stand mit CloudNet und einer Runde pro Server (Rückfallebene) |
| `feat/new-cloud-system` | Umbau: mehrere Matches pro Server (ForceItemBattle bleibt bei einer Runde pro Server) |
| `feat/crimx-cloud` | Eigenes Cloud-System, CloudNet ist hier entfernt (Plan: `docs/roadmap/03-cloud.md`) |
| `ws/<paket>` | Ein Arbeitspaket des Umbaus in einem eigenen Worktree, wird nach `feat/new-cloud-system` gemergt |

## Roadmap (Branch `feat/new-cloud-system`)

Plan, Vertrag und ein Auftrag pro Paket liegen in `docs/roadmap/` (Einstieg: `README.md`, Ablauf: `WORKFLOW.md`).
Arbeitest du an einem Paket, gelten zusätzlich sein Auftrag und `00-contract.md`: nur die Dateien unter „Gehört dir“ ändern,
den Vertrag nicht anfassen, am Ende ein Bericht mit offenen Punkten und Wünschen an den Vertrag.

## Repo-Struktur

```
teamcrimxV2/
├── CrimxCloudProtocol/ Protokoll des eigenen Cloud-Systems (Pakete, JSON, WebSocket-Client), nur Gson
├── CrimxCloud/        Controller des eigenen Cloud-Systems (eigenständige Anwendung, Plan: docs/roadmap/03-cloud.md)
├── CrimxProxy/        Velocity-Plugin des eigenen Cloud-Systems (Server, Lobby, Fallback, Tab, MOTD, Wartung, /cloud)
├── CrimxAPI/          Plattformunabhängig: Daten, MongoDB, Services. Kennt kein Paper.
├── CrimxPaper/        Das Plugin "CrimxAPI" für jeden Paper-Server (bündelt CrimxAPI + Libraries)
├── CrimxLobby/        Lobby-Plugin
├── MlgWars/           MlgWars-Minispiel
├── Bingo/             Bingo-Minispiel
├── BedWars/           Klassisches BedWars (Bronze/Eisen/Gold) auf AdvancedSlimePaper
├── ForceItemBattle/   ForceItemBattle (Paper-Plugin mit Bootstrapper), übernommen aus dem eigenen Repo
├── Keksturm/          Team-Strategiespiel (Cookies, Maschinen, Turm) auf AdvancedSlimePaper
├── CrimxUtils/        Admin-Werkzeuge für jeden Server: Weltverwaltung (/world, wie Multiverse)
├── CaptureTheFlag/    Alter 1.19-Code, NICHT im Build, noch nicht migriert
├── gradle/libs.versions.toml   Alle Versionen
├── build.gradle.kts / settings.gradle.kts
├── docs/              SETUP.md (Referenz), ERSTE-EINRICHTUNG.md, roadmap/, keksturm/ (Recherche zum Spielprinzip)
├── scripts/           worktree.sh, map-convert/ (alte Maps auf die aktuelle Version umwandeln)
└── CLAUDE.md, README.md, compose.yaml, .env.example
```

Package-Basis: `de.fel1x.teamcrimx.<modul>`.

### CrimxAPI (`crimxapi`)

| Package | Inhalt |
|---|---|
| `CrimxAPI`, `CrimxConfig` | Einstiegspunkt, genau eine Instanz pro JVM (`CrimxAPI.get()`), besitzt den einzigen MongoClient |
| `database` | `MongoDB` (Helfer, immer per `_id` + atomaren Operatoren), `MongoDBCollection` |
| `network` | `NetworkBridge` (Interface zur Cloud), `cloud.CrimxCloudBridge` (einzige Implementierung, spricht mit dem Hub von CrimxCloud), `ServerInfo` (inkl. `lobby`), `NetworkListener` |
| `user` | `UserService`, `NetworkUser` (Collection `users`) |
| `coins` | `CoinService` (atomar, nie negativ) |
| `friends` | `FriendService`, `FriendSetting`, `FriendResult` |
| `party` | `PartyService`, `Party`, `PartyResult` |
| `clan` | `ClanService`, `Clan`, `ClanResult` |
| `cosmetic` | `CosmeticService`, `CosmeticCategory`, `CosmeticData` (nur Daten, keine Effekte) |
| `nick` | `NickService` (Auto-Nick-Einstellung, Skin-Pool `nick_skins`, belegte Namen `nicks`), `NickSkin` |
| `queue` | `QueueService`, `QueueEntry` – die Warteschlange des QuickJoins für das ganze Netzwerk (Collection `queue`) |
| `text` | `Prefix`, `Messages` – das Nachrichtenformat, siehe unten |
| `server` | `ServerType` |

### CrimxPaper (`crimxpaper`)

| Package | Inhalt |
|---|---|
| `CrimxPaper` | Plugin-Hauptklasse, startet `CrimxAPI`, hält Cosmetics, Scoreboard-Library, NPCs, Ränge |
| `command` | `/coins`, `/friend`, `/party`, `/clan`, `/joinme`, `/cosmeticdebug`, `/nickskin`, `/nicklist` |
| `cosmetic` | Cosmetic-Framework (`BaseCosmetic`, `Gadget`, `CosmeticRegistry`, `CosmeticManager`) und Implementierungen |
| `event` | Bukkit-Events: `PlayerCoinsChangeEvent`, `FriendStatusEvent`, `ClanUpdateEvent`, `NpcInteractEvent` |
| `listener` | Join/Quit, Netzwerk-Events |
| `network` | `PaperNetworkBridge` (lokale Abkürzungen über der `CrimxCloudBridge`, meldet „bereit“ beim ersten Tick und „stoppt“ beim Abschalten) |
| `game` | Gemeinsames Spiel-Gerüst: `WaitingLobby` (Wartelobby mit Top-3-NPCs), `GamePlayers` (Join-/Quit-Meldung, Reset), `LobbyTransfer`, `SetupMode` (Start-Property `setup`), `IdleShutdown` (leere Server beenden) |
| `game.timer` | `GameTimer<Plugin, State>` (eine Phase), `GameTimers` (aktive Phase), `EndingTimer` (Countdown, Lobby-Transfer, Shutdown) |
| `game.chat` | `GameChatListener` + `GameChatRules`: Spectator-Chat, Team-Chat mit `@a`, gg/bg-Coins |
| `game.stats` | `StatsRepository` (Zähler per `$inc`, Ranking mit Index, Top-Spieler), `PlayerStats`, generischer `StatsCommand` |
| `game.scoreboard` | `GameSidebars` (Sidebar-Layout Titel/Wert, Tab-Header), `TeamTabList` (Team-Präfixe in Tab und Nametag) |
| `game.team` | `TeamSelectorGui` + `SelectableTeam` (Teamauswahl, nur geänderte Slots neu), `PartyTeams` (Party-Mitglieder ins selbe Team) |
| `game.vote` | `Voting<T>` (Abstimmung der Wartelobby mit erzwingbarer Option), `MapVote<M>` (Map-Voting mit Permission) |
| `game.combat` | `LegacyCombat` (1.8-Kampf: kein Angriffs-Cooldown, kein Sweep) |
| `game` (`TestRound`) | Testrunden: Property `test` (Match bzw. Start-Property bei FIB), Argument `/start test`, Permission `<spiel>.start.test` |
| `world` | `SlimeMaps` (Maps als Slime-Welten in GridFS: Import, schreibgeschützt laden, speichern; nur auf AdvancedSlimePaper), `Position`, `BlockPos`, `Region` (Quader), `SetupMarkers` (schwebende Beschriftungen beim Map-Setup) |
| `npc` | `NpcManager` + `Npc`: eigene NPCs als `Mannequin`-Entity mit Skin, `TextDisplay`-Kopfzeile und drehendem `ItemDisplay`-Symbol; Kopf folgt Spielern, Nachmachen von Schleichen/Schlagen, Sichtbarkeit pro Spieler, Klicks als `NpcInteractEvent` (`event`) |
| `rank` | `RankService` (LuckPerms: Prefix, Tab, Nametags; echter Rang genickter Spieler nur für Berechtigte) |
| `nick` | `NickManager` (Nick beim Login auf Spielservern), `NickNames` (Namensgenerator), `Nick` |
| `util` | `Tasks` (async/sync-Brücke) |
| `utils` | `ItemBuilder`, `Heads`, `Cuboid`, `ProgressBar`, `Titles`, `ParticleUtils`, … |

### CrimxLobby (`crimxlobby`)

`player` (Spielerzustand, Hotbar, Player-Hider, Baumodus), `inventory` (Navigator, Lobby-Switcher, Profil, Cosmetics/Coinshop), `npc` (NPCs, `GameMenu`/`ServerMenu`, `QuickJoinService` mit `QuickJoinVariant`s aus `GameVariants`, siehe Matchmaking), `scoreboard`, `spawn` (`spawns.yml`, `Spawn` mit Anzeigename, Kategorie, optional), `setup` (`LobbySetup`: Setup-Menü), `connectfour`, `listener`, `command` (u. a. `/forceitembattle <Teams> <Spieler>` für eigene FIB-Größen, `/setupserver <spiel>` startet einen Spielserver im Setup-Modus), `util` (`ServiceCache`, Texturen).

### Matchmaking (QuickJoin)

- CrimxCloud hält keine Spielserver vor (`min-services: 0` in den Spiel-Tasks). Server starten nur, wenn jemand wartet.
- Ein NPC öffnet das `GameMenu` des Spiels: pro Variante Wartende und laufende/offene Runden. Linksklick setzt den Spieler in die Warteschlange (`queue` in MongoDB) der `QuickJoinVariant`, Rechtsklick öffnet das `ServerMenu` (offene Runden beitreten, laufende zuschauen, Map, Spieler, MOTD aus `ServerInfo#motd`). Die Actionbar zeigt den Status, Hotbar-Slot 6 (Barriere) verlässt die Warteschlange. Von einer Party wartet nur der Leader (mit der Partygröße), die Mitglieder ziehen beim Verbinden nach.
- Testrunden: Admins mit `<spiel>.start.test` sehen eine eigene Kopie des `GameMenu`; Shift-Klick startet über `TestRoundService` ein neues Match (bzw. bei FIB einen neuen Server) mit der Property `test`, das mit dem ersten Spieler startet. In der Wartelobby geht dasselbe mit `/start test`. Eine Testrunde startet mit einem Spieler, und wer allein (ein Team) gestartet ist, gewinnt nicht als „letztes Team“; sonst ist sie eine normale Runde (Stats, Coins, andere dürfen joinen).
- Alle 2 s versucht jede Lobby, pro Variante `queue-handling:<id>` zu claimen. Die Gewinner-Lobby verteilt die freien Plätze joinbarer Server (vollster zuerst, längste Wartezeit zuerst) an Spieler aller Lobbys. Für übrige Spieler startet sie einen Server, wenn keiner hochfährt, abgesichert mit `queue-start:<id>` (`quickjoin.start-grace`). Nach `quickjoin.queue-timeout` fliegt ein Eintrag raus.
- Ein Spielserver, der wartet und `game-idle-minutes` (CrimxAPI-Config) leer bleibt, beendet sich wieder (`IdleShutdown`, nur solange er sich als joinbar meldet).
- Match-Server (Property `matches`, siehe unten): Die QuickJoin füllt zuerst offene Matches aller Server, legt dann auf Servern mit `match-capacity` > 0 neue Matches an (`MatchIds`, `MatchRouter#sendTo`) und startet erst danach einen neuen Server. Menüs zeigen Matches statt Server.

### Match-System (mehrere Runden pro Server)

Umgesetzt für BedWars, Keksturm, MlgWars und Bingo.

- **CrimxAPI `match`:** `MatchService` (Registry `matches`, Heartbeat 10 s, nach 30 s veraltet), `MatchAssignmentService` (`match_assignments`: Zuweisung vor dem Verbinden, 30 s), `MatchIds` (`counters`), `MatchRouter` (einziger Weg in ein Match; liegt der Spieler schon auf dem Server, geht eine Server-Nachricht `crimx:match-assign` über `NetworkBridge#sendServerMessage` raus), `MatchInfo#ofServer` für Server ohne Matches. Freunde, Party, JoinMe und Lobby-Menüs arbeiten mit Match-IDs.
- **CrimxPaper `game.match`:** Ein Spiel implementiert `MatchGame<M>` und erzeugt `GameMatch`-Unterklassen; der `MatchManager` (einer pro Server) nimmt Spieler an (Zuweisung → Rejoin → offenes Match → neues Match der `defaultSpec` → Lobby), versteckt Spieler anderer Matches, leitet Chat und Todesmeldungen ins Match, schließt leere Matches, recycelt den Server nach `matches.recycle-after` Matches und veröffentlicht `matches`, `match-capacity`, `match-count`.
- Spieler ohne Match stehen unsichtbar am Spawn der Hauptwelt (Weg zur Lobby, Kick nach 15 s).
- In Match-Code nie `Bukkit.broadcast`, `getOnlinePlayers()` oder den Bukkit-Scheduler: `match.audience()`, `members()`, `tasks()`. Meldungen, Titel, Sounds (Adventure `Sound`), Bossbars und Actionbars gehen an ein `Audience` (Match, Team wie `KtTeam#audience()`), nicht per Schleife über Spieler; Timer erben von `MatchTimer`, das Ende ist `MatchEndingTimer` (schließt das Match statt den Server). Quit-Meldungen schickt das Spiel selbst in `onQuit`.
- Jede Runde hat eigene Welten: Kopie der Wartelobby (`MatchLobbies`, Slime-Welt `lobby` im Bucket `<spiel>_lobby`, beim ersten Mal aus dem Ordner aus `spawns.yml` übernommen) und Kopie der Map; Weltnamen `MatchLobbies.worldName(match, "lobby"|"map")`.
- `/match list|tp|max|drain|lobby import` (`crimxapi.match.admin`).

### Map-Voting

BedWars, Keksturm und MlgWars bieten in der Wartelobby ein Map-Voting an: die zufällig geladene Map und bis zu `map-vote.options - 1` weitere (MlgWars: gleiche Teamgröße). Abstimmen dürfen nur Spieler mit `bedwars.mapvote` / `keksturm.mapvote` / `mlgwars.mapvote` (Hotbar: BedWars Slot 2, Keksturm und MlgWars Slot 3). Das Voting endet, sobald eine Forcemap zu spät wäre (BedWars/Keksturm bei 10 s, MlgWars bei 11 s), und lädt die Gewinner-Map über den Forcemap-Weg; die Runde wartet, bis sie geladen ist. Eine Forcemap bricht das Voting ab, eine von der Lobby erzwungene Map (Start-Property `map`) hat keins.

### MlgWars (`mlgwars`)

Läuft auf **AdvancedSlimePaper**. Maps stehen in `mlgwars_maps` (Größe, Erbauer, Positionen ohne Welt), ihre Welten als Slime-Welten im GridFS-Bucket `mlgwars_worlds`; der Server liest jede Welt einmal und lädt pro Runde eine Kopie. Mehrere Runden pro Server (`matches.max`, Match-System).

`MlgWars` (Hauptklasse: Map-Verwaltung, Kits, `MatchManager`, Listener mit `getMatch(player|world|entity)`), `MlgWarsMatch` (eine Runde: Map mit Forcemap und Voting, Wartelobby, Teams, Timer, Spielmodus, Rejoin als Zuschauer), `Data` (Rundenzustand eines Matches), `timer` (Idle → Lobby → Delay → PreGame → InGame → Ending), `maphandler` (`MapManager` mit Forcemap, `MapRepository`, `ChestFiller`, Spielmodi unter `gametype`), `objects` (`GamePlayer`, `MlgWarsTeam`, `GameMap`), `stats` (`StatsService`), `kit/rework` (Kit-Framework + 20 Kits, Tasks über `match.tasks()`), `inventories`, `listener`, `scoreboard`, `commands`, `utils` (`WinDetection`, `MatchRunnable`, …).

- Solo oder Team aus der Property `team` des Matches (QuickJoin `mlgwars-solo`/`mlgwars-team`), sonst `default-mode`; zufällige vollständige Map dieses Modus, Property `map` erzwingt eine.
- Wer eine laufende Runde verlässt, kommt nur als Zuschauer zurück.
- Setup nur auf einem Setup-Server (`setup-server: true` oder `/setupserver mlgwars`): `/setup …`, Wartelobby danach mit `/setup lobbyimport` nach `mlgwars_lobby`.

### Bingo (`bingo`)

Läuft auf **AdvancedSlimePaper** (Wartelobby pro Runde als Slime-Kopie aus `bingo_lobby`). Mehrere Runden pro Server (`matches.max: 2`, Match-System).

`Bingo` (Hauptklasse: Texturen, Map-Pool, Welt-Warteschlange, `MatchManager`, Listener mit `getMatch(player|world|entity)`), `BingoMatch` (eine Runde: Wartelobby, eigene Welt, Teams, Karte, Settings, Voting, Szenarien, Timer, Sieg, Rejoin), `game` (`BingoGame` Rundenzustand, `BingoSize` 2x1/4x1/8x1/16x1/2x2/4x2, `ItemTracker` prüft Inventare der Match-Spieler), `team` (`BingoTeam`, 16 `TeamColor`s), `item` (`ItemPool`, `BingoCard` 3x3, `BingoDifficulty`), `map` (Karte als Minecraft-Map: `CardRenderer`, `CardMaps` pro Match, `MapPool` verteilt Map-IDs geschlossener Matches neu, `ItemTextures`), `world` (`GameWorld` pro Match mit Vorgenerierung und Löschen des Ordners, `WorldGenerationQueue` – nur eine Vorgenerierung gleichzeitig, `ScaledBiomeProvider` für kleinere Biome), `settings` (Einstellungen, Schwierigkeits-Voting), `scenario` (Events), `inventory`, `scoreboard`, `timer`, `stats`, `listener`, `command`.

- Größe aus der Property `size` des Matches (QuickJoin `bingo-<größe>`), sonst `default-size`.
- Die Spieler warten in der Wartelobby, während die Welt generiert wird (Scoreboard zeigt Fortschritt oder Platz in der Warteschlange); der Countdown startet erst, wenn sie fertig ist.
- Rejoin, solange die Runde läuft: Team und Inventar bleiben. Nether und End sind gesperrt (geteilte Dimensionen).
- Setup nur auf einem Setup-Server (`setup-server: true` oder `/setupserver bingo`): `/setup setlobby|settop|lobbyimport`.

### BedWars (`bedwars`)

Läuft auf **AdvancedSlimePaper** (Paper-Fork, Branch `dev/26.3`, API `com.infernalsuite.asp:api`). Maps sind Slime-Welten im GridFS-Bucket `bedwars_maps` derselben MongoDB; der Server liest jede Map einmal und lädt pro Runde eine Kopie, eine neue Runde beginnt also immer mit der Originalmap. Ein Server spielt bis zu `matches.max` Runden gleichzeitig (Match-System).

`BedWars` (Hauptklasse: Repositories, Map-Cache, `MatchManager`, Listener, die über `getMatch(player|world|entity)` das Match finden), `BedWarsMatch` (eine Runde: Map, Wartelobby, Teams, Timer, Voting, Forcemap, Betten, Tode, Sieg, Rejoin solange das Bett steht), `arena` (`ArenaConfig`/`TeamConfig` als Dokumente in `bedwars_arenas`, `MapWorlds` für Slime-Welten, `ArenaRepository`), `game` (`GameMode` 4x1 bis 16x2, 16 `TeamColor`s, `BedWarsGame` mit gesetzten Blöcken, `BedWarsTeam`, `BedWarsPlayer` mit Kampf-Markierung), `spawner` (`SpawnerTask`: Bronze 0,5 s, Eisen 10 s, Gold 30 s, mit Obergrenze), `shop` (`ShopCatalog` klassischer Gomme-Shop, `ShopGui`, `Currency` per PDC), `special` (Rettungsplattform, Warp-Pulver, Fallschirm, TNT-Schaf, Unsichtbarkeit), `setup` (Setup-Server: Import, Hotbar-Werkzeuge, Speichern), `listener`, `scoreboard`, `timer`, `stats`, `inventory`, `command`.

- Modus aus der Property `mode` des Matches (QuickJoin-Variante), sonst `default-mode`; zufällige spielbare Map dieses Modus, Property `map` erzwingt eine (ohne Voting).
- Forcemap (Permission `bedwars.forcemap`) tauscht vor der Runde die Map gegen eine andere desselben Modus; die Teams bleiben.
- Parties: CrimxAPI zieht die Mitglieder dem Leader nach, `PartyTeams` setzt sie ins Team der Party (bzw. in ein Team mit genug Platz) oder meldet, dass kein Platz frei ist.
- Maps einrichten nur auf einem Server mit `setup-server: true`: `/bw setup import <ordner> <map>`, `/bw setup create <map> <modus>`, Werkzeuge der Hotbar, `/bw setup save`. Nur vollständige Maps werden für Spielserver freigegeben.
- Wartelobby: `/bw setup lobby`, `top <1-3>`, `lobbyimport` (übernimmt den Weltordner nach `bedwars_lobby`).

### ForceItemBattle (`forceitembattle`)

Jedes Team bekommt eine eigene zufällige Reihenfolge aller Items aus dem `ItemPool` und muss in der Spielzeit so viele wie möglich finden; Joker (Barriere) überspringen ein Item. Gespielt wird in der **Hauptwelt** des Servers (mit Nether und End), die Wartelobby liegt in einer eigenen Welt (`spawns.yml`, `/setup setlobby`).

`ForceItemBattle` (Hauptklasse, Spielablauf, Coins am Ende), `ForceItemBattleBootstrap` (registriert vor dem Laden der Welten das Datapack für kleinere Biome, `world`), `game` (`FibGame`, `FibPlayer` per UUID für Rejoin, `GameSize` bis 18x16, `ItemTracker` prüft Inventare und verarbeitet Joker), `team` (`FibTeam`, 18 `TeamColor`s), `item` (`ItemPool`, `IconManager` und `ResourcePack` für die Item-Icons in der Bossbar), `settings`, `timer` (Idle → Lobby → PreGame → InGame → Results → Ending), `listener`, `scoreboard`, `inventory`, `stats`, `command`.

- **Paper-Plugin** (`paper-plugin.yml`), weil nur ein Bootstrapper die Weltgenerierung ändern kann. Commands stehen deshalb nicht im YAML, sondern werden als `TabExecutor` über `ExecutorCommand` registriert. Der Bootstrapper darf nichts aus CrimxAPI anfassen.
- Größe aus der Start-Property `size` (NPC der Lobby oder `/forceitembattle <Teams> <Spieler>`), sonst `default-size`.
- Spielzeit per Voting in der Wartelobby (`duration.options`), `forceitembattle.force` legt sie fest; Joker fest aus der Config.
- Am Ende Showcase aller Teams (`ResultsTimer`), danach Rangliste, Coin-Meldungen und der normale `EndingTimer`. Coins und Stats werden schon beim Rundenende geschrieben, die Meldungen kommen erst nach dem Showcase.
- Das Resourcepack mit den Icons liegt beim GitHub-Release 1.2.0 des alten Repos (`resource-pack.url`/`sha1`); `resourcepack/icons.txt` ist die Icon-Liste genau dieses Packs.

### Keksturm (`keksturm`)

Läuft auf **AdvancedSlimePaper**. Teams sammeln Cookies (Goldblöcke der Mitte, Maschinen, Cookie-Blöcke, Cookie-Regen) und bezahlen damit beim Baumeister Turmblöcke, die ihr Lehrling Block für Block setzt. Wer den Turm als Erstes füllt, gewinnt; nach `max-game-minutes` endet die Runde unentschieden. Spielmodus und Mechaniken sind an ein bekanntes Spielprinzip angelehnt, Namen und Texte sind eigene (NPC-Namen über `names.builder`/`names.apprentice`).

`Keksturm` (Hauptklasse: Repositories, Map-Cache, Maschinen-Strukturen für alle Matches, `MatchManager`, Listener mit `getMatch(player|world|entity)`), `KtMatch` (eine Runde mit allen Helfern: NPCs, Shop-GUIs, Fortschritt, Maschinen, Lehrling, Upgrades, Goldblöcke, Cookie-Blöcke, Regen, Tipps, `GameLoop` über `match.tasks()`), `arena` (`ArenaConfig`/`TeamConfig` in `keksturm_arenas`, `Variant` 6x1/4x2/4x3, `NpcType`, `MachineStructures`), `game` (`KtGame` mit gesetzten Blöcken, Cookie-Blöcken, Minen, Fallen, Maschinen; `KtTeam` mit Teamkonto und Upgrades; `KtPlayer` per UUID für Rejoin), `economy` (`CookieItems` per PDC, `Payment`: Inventar oder Teamkonto, nie gemischt, `GoldBlocks`, `CookieBlocks`), `tower` (`Tower`, `TowerBuilder` mit dem Lehrling), `machine` (`MachineManager`, `PlacedMachine`, `MachineType`), `upgrade` (`Upgrade` mit drei Kategorien, `UpgradeEffects`), `shop` (Händler, Hexe, Bankier, Baumeister als Villager/Hexe, GUIs je Spieler gecacht), `item` (`SpecialItem` + Listener), `event` (`CookieRain`, `ProgressTracker`, `LobbyTips`), `setup`, `listener`, `scoreboard`, `timer` (Preparing → Idle → Lobby → InGame → Ending, `GameLoop` für jeden Tick), `stats`, `inventory`, `command`.

- Mehrere Runden pro Server (`matches.max`, Match-System). Variante aus der Property `variant` des Matches (QuickJoin), sonst `default-variant`; zufällige spielbare Map dieser Variante, Property `map` erzwingt eine. Forcemap wie bei BedWars (`keksturm.forcemap`).
- Rejoin, solange die Runde läuft: Team und Inventar bleiben (`KtPlayer#setPresent` unterscheidet „im Match“ von „online“).
- Wartelobby pro Match aus `keksturm_lobby` (`/kt setup lobbyimport`).
- Alle Zahlen (Preise, Maschinen, Upgrades, Fortschritte, Tipps, Regen) stehen in der `config.yml`; Werte, die als Annahme markiert sind, sind noch zu prüfen.
- 1.8-Kampf über `LegacyCombat` (`legacy-combat`), kein Hunger, Inventar bleibt beim Tod, nur ein Teil der getragenen Cookies fällt.
- Maps einrichten nur auf einem Server mit `setup-server: true`:
  - `/kt setup import <ordner> <map>`, `/kt setup create <map> <variante>`, `/kt setup edit <map>`
  - Hotbar: Auswahl (Ecken, Sneak-Rechtsklick: als Spielbereich, Mitte, Regenbereich, Maschinenfläche oder Maschine verwenden), Spawn, NPC, Lehrling, Turm, Spectator, Anzeige, Team wechseln
  - Turm: Blöcke mit dem Markierungsblock (`setup.tower-marker`) bauen und einen davon mit dem Turm-Werkzeug abbauen; alle verbundenen werden übernommen (von unten nach oben, je Ebene ab dem Lehrling). Beim Speichern werden die Markierungen zu Luft. Alle Türme brauchen gleich viele Blöcke.
  - Maschinen einmalig auf einer beliebigen Map bauen, auswählen und mit `/kt setup machine <typ>` speichern; ohne Struktur ist eine Maschine ein einzelner Block
  - `/kt setup undo`, `/kt setup info`, `/kt setup save` (nur vollständige Maps werden freigegeben)

### Nick-System

- Nur auf Spielservern (nicht in Lobbys, nicht im Setup-Modus). Wer `crimxapi.nick` hat und in der Lobby Auto-Nick (Hotbar-Slot 4) eingeschaltet hat, loggt sich mit generiertem Namen (`nick.first-words`/`second-words` der CrimxPaper-Config, nie der Name eines bekannten Spielers) und einem Skin aus dem Pool ein; Meldung „Dein Nickname“ in Chat und Actionbar.
- Das Login-Profil wird in `AsyncPlayerPreLoginEvent` ersetzt, Name und Skin sind also für alle gleich (keine Pakete).
- Alle sehen den Standardrang. Party-Mitglieder (beim Join) und `crimxapi.nick.see` sehen in Tab/Nametag (außerhalb der Runde) den echten Rang und im Spielchat `[Rang] Nick (Name)`.
- Skins: `/nickskin add [spieler]`, `count`, `clear` (`crimxapi.nick.admin`). `/nicklist` zeigt genickte Spieler des Servers.
- Gespeicherte Namen (users, Stats) sind immer die echten: `NickManager#getRealName`, `StatsRepository` erledigt das selbst.

### CrimxCloud (`de.fel1x.teamcrimx.cloud`)

Eigenständige Anwendung, ersetzt CloudNet. `CrimxCloudProtocol` (Pakete als sealed `Packet`-Records, JSON über Gson, `CloudClient` auf dem JDK-WebSocket), `CrimxCloud` (Controller), `CrimxProxy` (Velocity-Plugin).

- Controller: `task` (YAML-Tasks und Gruppen), `software` (Paper/Velocity über die Fill-API, ASP über die InfernalSuite-API, regelmäßige Update-Prüfung, alte Builds aufräumen; `software/asp.jar` hält einen ASP-Build fest), `server` (`ServerManager`: Start aus Templates, `min-services`, Startplätze `max-parallel-starts`, Start-Timeout, Absturzerkennung, geordnetes Herunterfahren; `ServerFiles` setzt `server.properties`, Forwarding, `velocity.toml`), `hub` (WebSocket-Hub mit Token, Spieler-Registry, gebündelte `ServerUpdate`s), `command` (Konsole, `/cloud`, Panel), `console` (JLine), `panel` (Javalin, Argon2id, TOTP, CSRF, Live-WebSocket).
- Lebenszyklus eines Servers: `PREPARED` → `STARTING` (bis `Ready` beim ersten Tick) → `ONLINE` → `STOPPING`. Ein Server, der sich selbst beendet, schickt vorher `Stopping`; Exit-Code 0 gilt ebenfalls als sauber.
- Neue Pakete: Record in `Packet` ergänzen (sealed, Switches meckern), Controller (`Hub`), `CrimxCloudBridge` und `CrimxProxy` anpassen; bei inkompatiblen Änderungen `PROTOCOL_VERSION` erhöhen.

### CrimxUtils (`crimxutils`)

Eigenes Admin-Plugin für jeden Server (`depend: CrimxAPI` nur für das Nachrichtenformat). `/world` (Permission `crimxutils.world`):

- `list` (Klick teleportiert), `tp <welt> [spieler]`, `create <name> [normal|flat|void|amplified|largebiomes|nether|end] [seed]`
- `load <ordner> [typ]` (unbekannte Ordner werden übernommen), `unload <welt> [nosave]` (Spieler gehen zur Hauptwelt)
- `info [welt]`, `setspawn`, `spawn`, `autoload <welt> <an|aus>`, `remove <welt>` (Ordner bleibt)

`world/WorldRegistry` speichert die Welten mit ihrem Typ in `plugins/CrimxUtils/worlds.yml` und lädt die mit Autoload beim Start. Void-Welten bekommen eine Plattform unter dem Spawn (`void-platform`, `void-spawn-y`). Lobby und Spiele haben CrimxUtils als `softdepend`, damit ihre Welten schon mit dem richtigen Generator geladen sind. Löschen von Welten ist bewusst nicht eingebaut.

## Architektur-Regeln

0. **Neue Spiele bauen auf `crimxpaper.game` auf** (Timer, Ende, Chat, Stats, Scoreboard, Teamauswahl, Wartelobby) statt eigene Kopien anzulegen.

1. **`CrimxAPI` bleibt frei von Paper/Bukkit.** Nur Adventure, MongoDB und `CrimxCloudProtocol` (ausschließlich in `network.cloud`) sind erlaubt.
2. **Cloud nur über `NetworkBridge`.** Kein Spiel- oder Lobby-Plugin spricht direkt mit dem Hub. Fehlt etwas, werden Interface und Protokoll (`Packet`) erweitert.
3. **Nie blockierend auf dem Main-Thread.** Alle Services, `NetworkBridge`-Abfragen und MongoDB-Aufrufe blockieren. Muster:
   ```java
   Tasks.async(() -> api.coins().get(uuid), coins -> player.sendMessage(...)); // Supplier async, Callback auf Main-Thread
   ```
4. **Datenbank:** Dokumente immer per `_id` ansprechen, Änderungen mit `$inc`, `$set`, `$addToSet`, `$pull` oder bedingten Updates. Nie erst lesen, dann das ganze Dokument zurückschreiben.
5. **Ein MongoClient pro Server.** `CrimxAPI.init(...)` nur in `CrimxPaper`, sonst überall `CrimxAPI.get()`.
6. **Netzwerkweite Events** kommen auf jedem Server an. Was nur einmal passieren darf, über `MongoDB#tryClaim` absichern.
7. **Caching:** Daten einmal beim Join laden und im Speicher halten (z. B. `LobbyPlayer`, `GamePlayer`, `CosmeticManager`). Inventare einmal bauen und nur geänderte Slots aktualisieren. Cloud-Daten in der Lobby über `ServiceCache`.
8. **Scoreboards** über scoreboard-library (Sidebar, Teams), **Inventare** über triumph-gui, **NPCs** über `crimxpaper.npc` (echte Entities, kein npc-lib: dessen PacketEvents läuft nicht mit Adventure 5), schwebende Texte und Items über `TextDisplay`/`ItemDisplay`. Keine eigenen Packet-Hacks, kein Reflection auf NMS.
9. **Ergebnisse statt Exceptions:** Services liefern Enums wie `FriendResult` oder `OptionalInt`; Commands übersetzen sie in Meldungen.
10. **Kein Polling der Datenbank in Tick-Schleifen.**

## Nachrichtenformat

**Immer: Prefix, dunkelgrauer Punkt, Nachricht.**

```
Coins ● Du besitzt momentan 500 Coins
```

Regeln:

- Jede Chat-Nachricht beginnt mit einem Prefix aus `Prefix` (`NETWORK`, `COINS`, `FRIENDS`, `PARTY`, `CLAN`, `GADGETS`, `LOBBY`, `MLGWARS`, `BINGO`, `BEDWARS`, `FORCE_ITEM_BATTLE`, `KEKSTURM`, `JOIN_ME`, `NICK`). Neue Prefixe über `Prefix.of("Name", Farbe)`.
- Der Trenner ist immer `Prefix.SEPARATOR` (` ● ` in Dunkelgrau). Nie selbst zusammenbauen.
- **Kein Punkt am Ende** einer Nachricht.
- **Kein Fett, kein Kursiv.** Simpel und schlicht.
- Nur Adventure-Components. **Keine `§`- oder `&`-Codes**, kein `LegacyComponentSerializer` (einzige Ausnahme: das Einlesen von LuckPerms-Prefixen in `RankService`).
- Farben: Grundtext Grau, hervorgehobene Werte Gelb (`Messages.hl`), Fehler Rot, Erfolg Grün.
- Texte für Spieler auf Deutsch, Code und Kommentare auf Englisch.

Immer über `Messages` bauen:

```java
player.sendMessage(Messages.info(Prefix.COINS, "Du besitzt momentan ", Messages.hl(coins + " Coins")));
player.sendMessage(Messages.error(Prefix.PARTY, "Du bist in keiner Party"));
player.sendMessage(Messages.success(Prefix.MLGWARS, "Die Runde beginnt"));
```

Strings werden in der Grundfarbe gesetzt, Components behalten ihre eigene Farbe.

### Items und Inventare

- Item-Namen: `● Name`, Punkt dunkelgrau → `Messages.itemName("Teleporter", NamedTextColor.GREEN)`.
- Lore-Zeilen ohne Kursiv → `Messages.item("Text", NamedTextColor.GRAY)`. Der `ItemBuilder` entfernt Kursiv automatisch.
- Werte in Lore: `Bezeichnung ● Wert` mit `Prefix.SEPARATOR`.
- Inventar-Titel: `● Titel`.
- Listeneinträge im Chat: `Prefix.BULLET` vor dem Eintrag.

## Code-Stil

- Java 25: `record` für Daten/Snapshots, Pattern Matching (`instanceof X x`), Switch-Ausdrücke.
- Feldzugriffe mit `this.`.
- `@Nullable` (JetBrains) dort, wo `null` zurückkommen kann.
- Javadoc auf Englisch für öffentliche Klassen und nicht offensichtliche Methoden. Kommentare erklären das Warum, nicht das Was.
- Keine Instanziierung per Reflection: Registries mit Konstruktor-Referenzen (`KitRegistry`, `CosmeticRegistry`, `ImplementedMode`).
- Keine `catch (Exception ignored)` ohne Grund; Fehler loggen.
- Commands implementieren `TabExecutor` und liefern Tab-Vervollständigung.
- Konfigurierbare Werte in die `config.yml` des Plugins, nicht hart im Code (Tasks, Lobby-Task, Map-Regeln, …).
- Keine Metadaten über `FixedMetadataValue` in neuem Code (veraltet); Zustand in eigenen Objekten oder per PersistentDataContainer.

## Tooling

| Zweck | Befehl / Ort |
|---|---|
| Alles bauen | `./gradlew build` |
| Ein Modul kompilieren | `./gradlew :MlgWars:compileJava` |
| In einen Cloud-Ordner verteilen | `./gradlew deployCloud [-PcloudDir=…]` (Standard `run/cloud`): Controller als `CrimxCloud.jar`, alle eigenen Plugins in ihre Templates, LuckPerms (Paper/Velocity, Version in `libs.versions.toml`) in die globalen Templates, Jars der globalen Templates auch in statische Server, Configs von CrimxAPI und LuckPerms einmalig mit dem Login aus `.env` |
| MongoDB lokal | `compose.yaml` + `.env` (Vorlage `.env.example`), `docker compose up -d` – startet Felix selbst |
| Versionen | `gradle/libs.versions.toml` (neue Abhängigkeiten immer dort eintragen) |
| Jars | `CrimxPaper/build/libs/CrimxAPI-*.jar`, `CrimxLobby/build/libs`, `MlgWars/build/libs`, `Bingo/build/libs`, `BedWars/build/libs`, `ForceItemBattle/build/libs`, `Keksturm/build/libs`, `CrimxUtils/build/libs`, `CrimxCloud/build/libs/CrimxCloud-*.jar`, `CrimxProxy/build/libs` |
| Integrationstests | `CRIMX_TEST_MONGO_URI=mongodb://… ./gradlew :CrimxAPI:test` (ohne Variable übersprungen) |

- Gradle 9.7.1 mit Kotlin-DSL, Toolchain Java 25.
- `CrimxPaper` wird mit Shadow gebaut und bündelt `CrimxAPI` (mit `CrimxCloudProtocol`), MongoDB-Treiber, triumph-gui, scoreboard-library und den Slime-Loader für MongoDB (die ASP-API liefert der AdvancedSlimePaper-Server). Adventure, Gson und Annotations liefert Paper.
- `CrimxLobby`, `MlgWars`, `Bingo`, `BedWars`, `ForceItemBattle` und `Keksturm` nutzen `CrimxPaper` nur `compileOnly` – zur Laufzeit kommt alles aus dem CrimxAPI-Plugin.

## Server-Setup (Kurzfassung)

Die ausführliche Anleitung (Controller, Tasks, Templates, Proxy, LuckPerms, jedes Plugin, Permissions, Tests) steht in `docs/SETUP.md`; bei Änderungen an Configs, Befehlen oder Permissions dort mitpflegen.

- Controller: `./gradlew deployCloud`, dann `java -jar CrimxCloud.jar` im Cloud-Ordner; der erste Start legt Tasks, Gruppe `paper` und Template-Ordner an. Paper, Velocity und AdvancedSlimePaper lädt er selbst und schaut regelmäßig nach neuen Builds (`software.update-check-hours`).
- Proxy: Task `Proxy` (statisch, 25565) mit `CrimxProxy-*.jar` und LuckPerms Velocity im Template `global/velocity`.
- Jeder Paper-Server (Template `global/paper` über die Gruppe `paper`): `CrimxAPI-*.jar`, `CrimxUtils-*.jar`, LuckPerms.
- MlgWars: **AdvancedSlimePaper** statt Paper, dazu LibsDisguises und FastAsyncWorldEdit. Maps: `/setup`, dann `/setup import <ordner> <map> <größe>` oder `/setup migrate` (übernimmt die alten `plugins/MlgWars/maps/*.yml` samt Weltordnern), Positionen mit `/setup edit <map>` und `setspawn`/`setspectator`/`setloc`/`setmiddle`.
- BedWars: **AdvancedSlimePaper** statt Paper (CrimxAPI-Plugin läuft dort unverändert), dazu `BedWars-*.jar`. Ein eigener Setup-Server (`setup-server: true` in `plugins/BedWars/config.yml`) zum Einrichten der Maps.
- Bingo: **AdvancedSlimePaper**. Lädt die Item-Texturen für die Karte einmalig von Mojang nach `plugins/Bingo/textures/<version>/` – den Ordner mit `copy` ins Template legen. Wartelobby auf einem Setup-Server mit `/setup setlobby`, `settop`, `lobbyimport`.
- ForceItemBattle: `ForceItemBattle-*.jar` neben `CrimxAPI-*.jar`. Das Template enthält die Wartelobby-Welt, aber **nicht** die Spielwelt (`world`, `world_nether`, `world_the_end`) – sie wird bei jedem Start neu generiert, mit kleineren Biomen (`world.biome-size`). Wartelobby: `/setup`, `/setup setlobby`, `/setup settop <1-3>`.
- Keksturm: **AdvancedSlimePaper**, dazu `Keksturm-*.jar`; ein Setup-Server (`setup-server: true` in `plugins/Keksturm/config.yml`) für Maps und Maschinen. Wartelobby: `/kt setup lobby`, `/kt setup top <1-3>`.
- Datenbank: `plugins/CrimxAPI/config.yml` (`mongodb.uri`, `mongodb.database`, `game-idle-minutes`; Lobbys kommen aus `lobby: true` der Tasks, `lobby-tasks` nur zusätzlich).
- Spiel-Tasks mit `min-services: 0`; die Queue der Lobby startet Server bei Bedarf.
- Lobby einrichten: Welten mit `/world` (CrimxUtils, z. B. `create lobby void`), dann `/setup` in der Lobby. Das Menü zeigt alle Positionen (gesetzt/fehlt, Welt, Koordinaten); Linksklick setzt, Rechtsklick teleportiert, Shift-Rechtsklick entfernt. NPCs spawnen sofort neu, „Markierungen“ zeigt schwebende Beschriftungen. Kurzformen: `/setup <POSITION>`, `/setup tp|remove <POSITION>`, `/setup markers`, `/setup check`, `/setup npcs`.
- Setup ohne Config-Änderung: `/setupserver <mlgwars|bingo|bedwars|forceitembattle|keksturm>` in der Lobby (Permission `crimxlobby.setupserver`) startet einen Server mit der Start-Property `setup: true`. Er spielt keine Runden, die QuickJoin nutzt ihn nie, der Admin wird verbunden, sobald er läuft; leer beendet er sich nach `setup-idle-minutes` (CrimxAPI-Config). BedWars/Keksturm/MlgWars/Bingo laufen dann als Setup-Server, ForceItemBattle startet mit aktivem `/setup`-Modus.

## MongoDB-Collections

| Collection | Inhalt |
|---|---|
| `users` | Name, Coins, Spielzeit, Skin, `currentClan`, `clanRequests` |
| `friends` | `friends`, `friendRequests`, `settings` |
| `parties` | `leader`, `members`, `invites` (UUID → Ablaufzeit) |
| `clan` | Name, Tag, Besitzer, Mitglieder |
| `cosmetics` | `registry.<KATEGORIE>.<ID>`, `selected<Kategorie>` |
| `lobby` | Letzte Position, Player-Hider, Spawn-Einstellung |
| `mlgwars` / `mlgwars_tournament` | Stats, gekaufte Kits, gewähltes Kit / Turnierpunkte |
| `bingo` | Items aufgesammelt/gecraftet, Spiele, Siege |
| `bedwars` | Kills, Tode, zerstörte Betten, Spiele, Siege |
| `forceitembattle` | Gefundene Items, eingesetzte Joker, Spiele, Siege |
| `keksturm` | Gesammelte Cookies, Spiele, Siege |
| `bedwars_arenas` | Map-Konfiguration (Modus, Spielbereich, Spawns, Betten, Shops, Spawner, `enabled`) |
| `bedwars_maps.*` | GridFS-Bucket mit den Slime-Welten der BedWars-Maps |
| `mlgwars_maps` | Map-Konfiguration von MlgWars (Größe, Erbauer, Positionen) |
| `mlgwars_worlds.*` | GridFS-Bucket mit den Slime-Welten der MlgWars-Maps |
| `keksturm_arenas` | Map-Konfiguration von Keksturm (Variante, Spielbereich, Mitte, Regen, pro Team Spawn, NPCs, Lehrling, Turmblöcke, Maschinenflächen, `enabled`) |
| `keksturm_maps.*` | GridFS-Bucket mit den Slime-Welten der Keksturm-Maps |
| `keksturm_machines` | Gebaute Maschinen als Minecraft-Strukturen (`_id` = Maschinentyp) |
| `nicks` | Belegte Nicknames (`_id` = Name klein, `uuid`, `server`) |
| `nick_skins` | Skin-Pool des Nick-Systems (`texture`, `signature`) |
| `queue` | Warteschlange des QuickJoins (`variant`, `size`, `lobby`, `since`) |
| `claims` | Kurzlebige Sperren für „nur einmal im Netzwerk“ |
| `matches` | Laufende Matches aller Server (`server`, `task`, `variant`, `map`, `state`, `players`, `spectators`, `maxPlayers`, `motd`, `properties`, `updatedAt` mit TTL) |
| `match_assignments` | Zuweisung eines Spielers an ein Match vor dem Verbinden (`_id` = UUID, `server`, `matchId`, `role`, `expiresAt` mit TTL) |
| `counters` | Zähler der Match-IDs (`_id` = `match:<Task>`) |
| `bedwars_lobby.*`, `keksturm_lobby.*`, `mlgwars_lobby.*`, `bingo_lobby.*` | GridFS-Buckets mit der Wartelobby von BedWars, Keksturm, MlgWars bzw. Bingo als Slime-Welt |

## Offene Punkte

- CaptureTheFlag ist noch auf dem 1.19-Stand und nicht im Build.
- FloorIsLava ist entfernt (Entscheidung Dezember 2026), ForceItemBattle bleibt bei einer Runde pro Server (Performance).
- CaptureTheFlag kann bei der Migration ebenfalls `crimxpaper.world.SlimeMaps` nutzen.
- Redis nur, falls Live-Updates zwischen Servern nötig werden – dann als weitere `NetworkBridge`-Implementierung bzw. Pub/Sub.
- Eigenes Cloud-System (CrimxCloud) auf `feat/crimx-cloud`: Controller, Hub, CrimxProxy und Web-Panel sind gebaut,
  CloudNet ist auf diesem Branch entfernt. Noch nicht gegen echte Server getestet (Testliste: `docs/SETUP.md` Abschnitt 14).
