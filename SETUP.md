# Setup des Netzwerks – Schritt für Schritt

Diese Anleitung richtet teamcrimxV2 von null ein: CloudNet, Datenbank, Ränge und danach jedes Plugin einzeln.
Gebaut wird mit `./gradlew build`, die Jars liegen danach unter `<Modul>/build/libs/`.

> Hinweise in *kursiv* sind Stellen, an denen sich CloudNet- oder Software-Details je nach Version unterscheiden können. Dort lieber einmal mit `help <befehl>` in der CloudNet-Konsole nachsehen.

---

## 0. Überblick

| Task | Software | Plugins im Template | `minServiceCount` |
|---|---|---|---|
| `Proxy` | Velocity | CloudNet-Bridge (kommt von CloudNet), LuckPerms (Velocity) | 1 |
| `Lobby` | Paper 26.3 | CloudNet-Bridge, LuckPerms, `CrimxAPI`, `CrimxUtils`, `CrimxLobby` | 1 (oder mehr) |
| `MlgWars` | AdvancedSlimePaper | + LibsDisguises, FastAsyncWorldEdit, `CrimxAPI`, `CrimxUtils`, `MlgWars` | **0** |
| `Bingo` | AdvancedSlimePaper | `CrimxAPI`, `CrimxUtils`, `Bingo` | **0** |
| `BedWars` | AdvancedSlimePaper | `CrimxAPI`, `CrimxUtils`, `BedWars` | **0** |
| `ForceItemBattle` | Paper 26.3 | `CrimxAPI`, `CrimxUtils`, `ForceItemBattle` | **0** |
| `Keksturm` | AdvancedSlimePaper | `CrimxAPI`, `CrimxUtils`, `Keksturm` | **0** |

Auf jedem Paper-Server laufen CloudNet-Bridge und LuckPerms mit, das gilt auch für die Spielserver in der Tabelle.

Spielserver laufen nicht dauerhaft. Die Warteschlange der Lobby startet sie, sobald jemand ein Spiel sucht, und ein leerer Server beendet sich nach `game-idle-minutes` von selbst.

Was wo gespeichert wird – wichtig für alles Weitere:

| Daten | Ort | Hinweis |
|---|---|---|
| Spielerdaten, Stats, Coins, Freunde, Party, Clans, Cosmetics, Nicks, Queue | MongoDB | netzwerkweit, nichts zu kopieren |
| Maps von MlgWars, BedWars, Keksturm (Welt + Positionen) | MongoDB (GridFS) | im Setup-Server eingerichtet, sofort für alle Spielserver da |
| Keksturm-Maschinen | MongoDB | ebenso |
| Lobby-Welt, `plugins/CrimxLobby/spawns.yml` | **Template** `Lobby` | nach dem Einrichten ins Template kopieren |
| Wartelobby-Welt + `plugins/<Spiel>/spawns.yml` aller Spiele | **Template** des Spiels | nach dem Einrichten ins Template kopieren |
| `plugins/CrimxUtils/worlds.yml` | **Template** | zusammen mit den Welten |
| Configs (`config.yml`) | **Template** | einmal anpassen |

Faustregel: **Alles, was in MongoDB liegt, bleibt. Alles, was ein Server in seinen eigenen Ordner schreibt, ist bei einem dynamischen Service nach dem Stoppen weg**, außer du kopierst es ins Template zurück.
*In CloudNet 4 geht das mit `service <Name> copy`. Ohne Angabe landet es im Standard-Template des Tasks, `help service` zeigt die Optionen.*

---

## 1. Voraussetzungen

1. **Java 25** auf dem Root-Server (CloudNet-Node und alle Services).
2. **MongoDB** (ab 6.x), erreichbar für alle Services. Ein Replica-Set ist nicht nötig.
   - Lege einen Benutzer an, z. B. mit Rechten auf die Datenbanken `network` und `luckperms`.
   - Die URI notieren, z. B. `mongodb://crimx:<passwort>@127.0.0.1:27017/?authSource=admin`.
3. **CloudNet 4.0.0-RC17** installiert und gestartet (Node läuft, Konsole erreichbar).
4. Die Jars des Projekts bauen:
   ```
   ./gradlew build
   ```
   Benötigt werden:
   - `CrimxPaper/build/libs/CrimxAPI-*.jar` → auf **jeden** Paper-Server
   - `CrimxUtils/build/libs/CrimxUtils-*.jar` → auf jeden Paper-Server (empfohlen)
   - `CrimxLobby/build/libs/CrimxLobby-*.jar` → Lobby
   - `MlgWars`, `Bingo`, `BedWars`, `ForceItemBattle`, `Keksturm` (`<Modul>/build/libs/*.jar`) → jeweils ihr Spielserver
5. Fremd-Plugins herunterladen:
   - LuckPerms (Bukkit/Paper **und** Velocity)
   - LibsDisguises, FastAsyncWorldEdit (nur MlgWars)
6. Server-Software:
   - Paper 26.3 (Lobby, ForceItemBattle)
   - AdvancedSlimePaper, Branch `dev/26.3` (MlgWars, Bingo, BedWars, Keksturm)

   *Falls CloudNet eine der beiden Versionen nicht in seiner Versionsliste anbietet, als eigene Version hinterlegen oder die Server-Jar im Template ablegen, so wie es deine CloudNet-Installation vorsieht.*

---

## 2. CloudNet: Tasks anlegen

Für jede Zeile der Tabelle aus Abschnitt 0 einen Task anlegen (`tasks setup` bzw. `create by <Task> <Typ>` – *je nach CloudNet-Version*). Pro Task gilt:

1. **Name** exakt wie in der Tabelle. Die Namen stehen auch in den Configs; wenn du andere wählst, dort anpassen:
   - `lobby-tasks` und `lobby-task` in den Configs
   - `mlgwars.task`, `bingo.task` usw. in der Lobby-Config
2. **Software/Version** wie in der Tabelle.
3. **`minServiceCount`**:
   - `Proxy` und `Lobby` mindestens 1
   - **alle Spiel-Tasks 0**
4. **`maintenance`** zum Einrichten ruhig an, später aus.
5. **Static** nein (dynamisch). Ausnahme: Wenn du die Lobby lieber direkt auf einem statischen Service baust, kannst du `Lobby` vorerst static machen und das später wieder umstellen.

Die Spiel-Tasks bekommen keinen eigenen Fallback. Spieler landen nach der Runde über `lobby-task` wieder in der Lobby.

---

## 3. LuckPerms für alle Server

1. LuckPerms in das Template **jedes** Paper-Tasks und in das `Proxy`-Template legen.
2. Alle LuckPerms-Instanzen bekommen dieselbe Datenbank, damit Ränge überall gleich sind. In `plugins/LuckPerms/config.yml` (bzw. auf Velocity `plugins/luckperms/config.yml`):
   ```yaml
   storage-method: mongodb
   data:
     address: 127.0.0.1:27017
     database: luckperms
     username: crimx
     password: <passwort>
     mongodb-connection-uri: ''      # alternativ die komplette URI hier
   messaging-service: pluginmsg      # Rangänderungen sofort auf allen Servern
   ```
3. Gruppen anlegen. Vorschlag: `default`, `vip`, `builder`, `admin`. Prefixe gehen als MiniMessage (`<red>[Admin] `) oder mit `&`-Codes; `RankService` versteht beides:
   ```
   lp creategroup vip
   lp group vip meta setprefix 100 "<gold>[VIP] "
   lp group vip setweight 100
   ```
   Das Gewicht sortiert die Tab-Liste.
4. Permissions vergeben (Liste in Abschnitt 9).

---

## 4. CrimxAPI – auf jeden Paper-Server

Template: in **alle** Paper-Tasks (`Lobby`, alle Spiele) `CrimxAPI-*.jar` nach `plugins/`.

1. Einmal starten, damit `plugins/CrimxAPI/config.yml` entsteht, oder die Datei direkt ins Template legen.
2. Anpassen:
   ```yaml
   mongodb:
     uri: "mongodb://crimx:<passwort>@127.0.0.1:27017/?authSource=admin"
     database: "network"
   lobby-tasks:            # Namen aller Lobby-Tasks
     - Lobby
   setup-idle-minutes: 10  # Setup-Server beenden sich so lange nach dem letzten Spieler
   game-idle-minutes: 5    # leere, wartende Spielserver beenden sich
   nick:                   # Wortlisten für generierte Nicknames
     number-chance: 60
     first-words: [ ... ]
     second-words: [ ... ]
   ```
3. Dieselbe `config.yml` in alle Paper-Templates legen. Am einfachsten über ein gemeinsames Template, das alle Tasks zusätzlich einbinden, z. B. `Global/paper` mit `plugins/CrimxAPI*`, LuckPerms und CrimxUtils.
4. Prüfen: Beim Start eines Services steht im Log keine MongoDB-Fehlermeldung, und beim ersten Join kommt „Willkommen auf teamcrimx.de! Deine Nutzerdaten wurden angelegt“.

---

## 5. CrimxUtils – Welten verwalten

Template: `CrimxUtils-*.jar` in jedes Paper-Template (gemeinsames Template, siehe 4.3).

Befehle (`crimxutils.world`):

```
/world list                              alle Welten, Klick teleportiert
/world create <name> [typ] [seed]        normal|flat|void|amplified|largebiomes|nether|end
/world load <ordner> [typ]               Ordner laden und übernehmen (z. B. eine kopierte alte Lobby)
/world tp <welt> [spieler]
/world unload <welt> [nosave]
/world info [welt] | setspawn | spawn
/world autoload <welt> <an|aus>          beim Serverstart laden
/world remove <welt>                     vergessen, Ordner bleibt
```

Welten und `plugins/CrimxUtils/worlds.yml` gehören ins Template des jeweiligen Tasks (siehe Faustregel oben).

---

## 6. Lobby einrichten

### 6.1 Template `Lobby`

```
plugins/CrimxAPI-*.jar          (+ config.yml aus Schritt 4)
plugins/CrimxUtils-*.jar
plugins/CrimxLobby-*.jar
plugins/LuckPerms-*.jar         (+ config.yml aus Schritt 3)
```

### 6.2 Config `plugins/CrimxLobby/config.yml`

- `lobby-task: Lobby`
- `quickjoin:`
  - `start-timeout` (Wartezeit für `/setupserver`)
  - `start-grace` (Abstand zwischen zwei Serverstarts derselben Variante)
  - `queue-timeout` (maximale Wartezeit in der Warteschlange)
- Pro Spiel:
  - `task` muss genau dem CloudNet-Task entsprechen.
  - Varianten in der Lobby: `bingo.sizes`, `bedwars.modes`, `forceitembattle.sizes`, `keksturm.variants`.
  - Optional `npc-skin` (texture + signature).
- `actionbar`: rotierende Texte in MiniMessage.

### 6.3 Welt und Positionen

1. Lobby-Service starten (Wartungsmodus an), als Admin joinen.
2. Welt anlegen oder übernehmen:
   - neu: `/world create lobby void`, dann `/world tp lobby` und bauen bzw. mit FAWE einfügen
   - alt: Ordner in den Service kopieren, dann `/world load <ordner>`
3. `/world setspawn` an der Stelle, an der neue Spieler erscheinen sollen.
4. `/setup` öffnen und alle **roten** Einträge setzen:
   - **Allgemein:** `Spawn`
   - **NPCs:** Coinshop, Selbsthilfezentrale, MlgWars, Bingo, BedWars, ForceItemBattle, Keksturm (sie erscheinen sofort)
   - **Navigator-Ziele:** wohin der Kompass teleportiert
   - Bedienung: Linksklick setzt, Rechtsklick teleportiert, Shift-Rechtsklick entfernt.
   - „Markierungen“ zeigt alle Positionen schwebend an, der rote/grüne Knopf listet, was noch fehlt.
5. Die Lobby-Welt muss beim Start geladen sein. Wenn sie nicht die Hauptwelt ist, `/world autoload lobby an` (Standard bei `create`/`load`).
6. **Ins Template zurückkopieren** (Welt, `plugins/CrimxLobby/spawns.yml`, `plugins/CrimxUtils/worlds.yml`):
   *`service Lobby-1 copy`*
7. Service neu starten und prüfen: Spawn, NPCs, Navigator, Scoreboard.

---

## 7. Spielserver einrichten

Für jedes Spiel gilt derselbe Ablauf:

1. **Template** des Tasks befüllen (Plugins siehe Tabelle in Abschnitt 0, plus Config aus Schritt 4).
2. **Config** des Spiels prüfen (`plugins/<Spiel>/config.yml`, `lobby-task: Lobby`).
3. In der Lobby **`/setupserver <spiel>`** (`crimxlobby.setupserver`).
   - Es startet ein Service desselben Tasks im Setup-Modus, und du wirst automatisch verbunden.
   - Der QuickJoin nutzt diesen Server nie.
   - Leer beendet er sich nach `setup-idle-minutes`.
4. **Wartelobby** einrichten (eigene Welt im Template) und Maps einrichten (siehe unten).
5. Wartelobby-Welt, `plugins/<Spiel>/spawns.yml` und ggf. `plugins/CrimxUtils/worlds.yml` **ins Template kopieren** (*`service <Name> copy`*).
   - Maps von MlgWars, BedWars und Keksturm liegen in MongoDB und müssen nicht kopiert werden.
6. In der Lobby über den NPC eine Runde testen.

**Map-Ordner zum Importieren:** Lege die alten Weltordner vor `/setupserver` in das Template des Spiels oder kopiere sie in den laufenden Setup-Service. Nach dem Import liegen sie in MongoDB und können wieder raus.

### 7.1 MlgWars (AdvancedSlimePaper)

- Plugins: `CrimxAPI`, `CrimxUtils`, `MlgWars`, LibsDisguises, FastAsyncWorldEdit, LuckPerms.
- `/setupserver mlgwars` startet als Setup-Server (alternativ `setup-server: true`); `/setup` geht nur dort.
- Wartelobby: `/setup setlobby`, `/setup settop <1-3>` (Top-3-NPCs), danach `/setup lobbyimport` (Bucket `mlgwars_lobby`; beim ersten Match passiert das automatisch aus dem Ordner aus `spawns.yml`).
- **Mehrere Runden pro Server** wie bei BedWars (Abschnitt 7.3): Config `matches` (`max: 4`, `recycle-after: 20`, …), `/match`. Solo/Team kommt von der QuickJoin, `default-mode` gilt für direkt verbundene Spieler.
- Maps:
  - `/setup import <ordner> <map> <größe>` übernimmt einen Weltordner nach MongoDB.
  - `/setup migrate` übernimmt alle alten `plugins/MlgWars/maps/*.yml` samt Weltordnern.
  - `/setup create`, `/setup edit <map>` und darin `setspawn`, `setspectator`, `setloc loc1|loc2`, `setmiddle middle1|middle2`.
  - `/setup list` zeigt die Maps; unvollständige werden nie gespielt.
- Config: `forcemap.allow-smaller-maps`, `map-vote.options`, `default-mode`, `matches`.
- Map-Änderungen nutzen erst Spielserver, die danach starten (jeder liest die Maps beim ersten Match).

### 7.2 Bingo (AdvancedSlimePaper)

- Plugins: `CrimxAPI`, `CrimxUtils`, `Bingo`, LuckPerms. **AdvancedSlimePaper** statt Paper, weil die Wartelobby jeder Runde eine Slime-Kopie ist.
- `/setupserver bingo` startet als Setup-Server (alternativ `setup-server: true`); `/setup` geht nur dort.
- Wartelobby: `/setup setlobby`, `/setup settop <1-3>` (Top-3-NPCs), danach `/setup lobbyimport` (Bucket `bingo_lobby`; beim ersten Match passiert das automatisch aus dem Ordner aus `spawns.yml`).
- **Mehrere Runden pro Server** (Match-System, Abschnitt 7.3): Config `matches` (`max: 2`, `recycle-after: 20`, …), `/match`. Die Größe kommt von der QuickJoin (`bingo-<größe>`), `default-size` gilt für direkt verbundene Spieler.
- Jede Runde erzeugt ihre eigene Welt (`<match>_world`) und generiert sie vor. Es läuft immer nur eine Vorgenerierung, weitere Runden warten (Scoreboard „Warteschlange“). Die Spieler warten so lange in der Wartelobby; der Countdown startet erst, wenn die Welt fertig ist. Nach der Runde wird der Weltordner gelöscht, Reste nach einem Absturz beim nächsten Start.
- Nether und End sind gesperrt (Portale führen nirgends hin), weil sich alle Runden eines Servers die Dimensionen teilen würden.
- Wer eine laufende Runde verlässt, kommt mit Team und Inventar zurück.
- Beim ersten Start lädt Bingo die Item-Texturen nach `plugins/Bingo/textures/<version>/`. **Diesen Ordner ins Template kopieren**, sonst lädt jeder Service sie neu.
- Config: `default-size`, `matches`, `world` (`radius`, `biome-scale`, `parallel-chunks`), `events`, `coins`.

### 7.3 BedWars (AdvancedSlimePaper)

- Plugins: `CrimxAPI`, `CrimxUtils`, `BedWars`, LuckPerms.
- `/setupserver bedwars` startet als Setup-Server; alternativ `setup-server: true` in der Config.
- Wartelobby: `/bw setup lobby`, `/bw setup top <1-3>`.
- Maps:
  1. `/bw setup import <ordner> <map>` (Weltordner nach MongoDB)
  2. `/bw setup create <map> <modus>` (oder `edit <map>`)
  3. Mit den Hotbar-Werkzeugen Spielbereich, Spawns, Betten, Shops und Spawner setzen. `/bw setup team <farbe|global>`, `spec`, `builder <name>`, `undo`, `info` helfen dabei.
  4. `/bw setup save`: Nur vollständige Maps werden für Spielserver freigegeben.
- Config: `default-mode`, `lobby-countdown`, `map-vote.options`, `coins`, `matches`.

**Mehrere Runden pro Server (Matches):** Ein BedWars-Server spielt bis zu `matches.max` (Standard 4) Runden gleichzeitig. Jede Runde heißt für Spieler wie ein eigener Server (`BedWars-12`) und hat eine eigene Kopie der Wartelobby und der Map; Spieler anderer Runden sind unsichtbar, Chat und Meldungen bleiben in der Runde.

- **Wartelobby:** Beim ersten Match übernimmt der Server den Weltordner aus `spawns.yml` (`lobby.World`) automatisch nach MongoDB (Bucket `bedwars_lobby`). Den Ordner und `spawns.yml` also weiter im Template lassen.
  - Lobby geändert (Setup-Server, Welt mit `/world load` geladen): `/bw setup lobby` bzw. `top <1-3>` setzen, dann `/bw setup lobbyimport`. Danach `spawns.yml` ins Template kopieren.
  - Auf einem Spielserver geht dasselbe mit `/match lobby import`. Positionen lassen sich dort in der Wartelobby eines Matches setzen (sie gelten für den Weltordner).
- **Config `matches`:** `max` (gleichzeitige Runden), `min-tps` (darunter keine neuen Runden), `recycle-after` / `recycle-hours` (danach nimmt der Server keine neuen Runden mehr an und beendet sich nach der letzten), `empty-close-seconds` (leere Runde wird geschlossen).
- **`/match`** (`crimxapi.match.admin`): `list`, `tp <Match>`, `max <Anzahl>` (sofort, bis zum Neustart), `drain` (keine neuen Runden, danach beenden), `lobby import`.
- `max-players` des Servers setzt das Plugin selbst auf mindestens 200; die Grenze pro Runde ist die Modusgröße.
- `minServiceCount` bleibt 0: Die QuickJoin legt Runden auf laufenden BedWars-Servern mit freier Kapazität an und startet nur dann einen neuen Server, wenn keiner mehr Platz hat.

### 7.4 ForceItemBattle (Paper, Paper-Plugin)

- Plugins: `CrimxAPI`, `CrimxUtils`, `ForceItemBattle`, LuckPerms.
- Das Template enthält die **Wartelobby-Welt**, aber **nicht** `world`, `world_nether`, `world_the_end`. Die Spielwelt wird bei jedem Start mit kleineren Biomen (`world.biome-size`) neu erzeugt.
- Wartelobby: `/setup`, `/setup setlobby`, `/setup settop <1-3>`.
- Config:
  - `default-size`
  - `duration.options` (Voting der Spielzeit)
  - `jokers`
  - `resource-pack.url`/`sha1` (zeigt auf das Pack des alten Repos, Release 1.2.0)
- Eigene Größen startet ein Admin in der Lobby mit `/forceitembattle <Teams> <Spieler>`.

### 7.5 Keksturm (AdvancedSlimePaper)

- Plugins: `CrimxAPI`, `CrimxUtils`, `Keksturm`, LuckPerms.
- `/setupserver keksturm` startet als Setup-Server; alternativ `setup-server: true`.
- Wartelobby: `/kt setup lobby`, `/kt setup top <1-3>`, danach `/kt setup lobbyimport` (Bucket `keksturm_lobby`; beim ersten Match passiert das automatisch aus dem Ordner aus `spawns.yml`).
- **Mehrere Runden pro Server** wie bei BedWars (Abschnitt 7.3): Config `matches` (`max: 4`, `recycle-after: 20`, …), `/match`.
- **Maschinen** einmalig (auf einer beliebigen Map):
  1. Maschine bauen.
  2. Mit dem Auswahl-Werkzeug markieren.
  3. `/kt setup machine <typ>`.
- **Maps:**
  1. `/kt setup import <ordner> <map>`
  2. `/kt setup create <map> <variante>` (oder `edit <map>`)
  3. Mit der Hotbar setzen:
     - Auswahl: Ecken setzen, mit Sneak-Rechtsklick als Spielbereich, Mitte, Regenbereich, Maschinenfläche oder Maschine verwenden
     - Spawn, NPC, Lehrling, Spectator, Anzeige, Team wechseln
  4. Turm: Blöcke mit dem Markierungsblock (`setup.tower-marker`) bauen und einen davon mit dem Turm-Werkzeug abbauen. Alle Türme brauchen gleich viele Blöcke.
  5. `/kt setup info` zeigt, was fehlt. Mit `/kt setup save` wird die Map gespeichert, freigegeben werden nur vollständige.
- Config: alle Zahlen (Preise, Maschinen, Upgrades, Regen, Tipps). Als Annahme markierte Werte noch prüfen.

---

## 8. Nick-System und Skin-Pool

1. Spieler mit `crimxapi.nick` sehen in der Lobby auf Slot 4 „Auto-Nick“. Ist er an, bekommen sie auf jedem Spielserver einen generierten Namen und einen Skin aus dem Pool.
2. Skin-Pool füllen (`crimxapi.nick.admin`), auf einem beliebigen Server:
   ```
   /nickskin add <spieler>     Skin eines Online-Spielers oder per Name nachschlagen
   /nickskin count
   /nickskin clear
   ```
   Ohne Skins im Pool bekommen genickte Spieler den Standardskin.
3. `crimxapi.nick.see` sieht den echten Rang und Namen; `/nicklist` zeigt genickte Spieler.

---

## 9. Permissions (Vorschlag)

| Permission | Wofür | Vorschlag |
|---|---|---|
| `crimxapi.nick` | Auto-Nick in Spielen | vip |
| `crimxapi.nick.see` | echte Namen genickter Spieler, `/nicklist` | admin |
| `crimxapi.nick.admin` | `/nickskin` | admin |
| `crimxapi.coins` | `/coins` für andere | admin |
| `crimxapi.joinme.bypass` | `/joinme` ohne Wartezeit | vip |
| `crimxapi.friend.forcejump` | zu Freunden springen trotz Einstellung | admin |
| `crimxapi.cosmetic.debug` | `/cosmeticdebug` | admin |
| `crimxlobby.vip` | VIP-Sichtbarkeit beim Player-Hider | vip |
| `crimxlobby.build` | `/build` | builder |
| `crimxlobby.setup` | `/setup` der Lobby | admin |
| `crimxlobby.setupserver` | `/setupserver` | admin, builder |
| `crimxlobby.forceitembattle.custom` | eigene FIB-Größen | admin |
| `crimxutils.world` | `/world` | admin, builder |
| `crimxapi.match.admin` | `/match` (Runden eines Match-Servers) | admin |
| `bedwars.mapvote`, `keksturm.mapvote`, `mlgwars.mapvote` | Map-Voting in der Wartelobby | vip |
| `bedwars.forcemap`, `keksturm.forcemap`, `mlgwars.forcemap` | Forcemap | admin |
| `bedwars.start`, `bingo.start`, `forceitembattle.start`, `keksturm.start`, `mlgwars.start` | `/start` | vip oder admin |
| `bedwars.setup`, `bingo.setup`, `forceitembattle.setup`, `keksturm.setup`, `mlgwars.setup` | Setup der Spiele | builder |
| `bingo.settings`, `bingo.force`, `bingo.skipitem` | Bingo-Einstellungen | admin |
| `forceitembattle.settings`, `forceitembattle.force` | FIB-Einstellungen, Spielzeit festlegen | admin |
| `mlgwars.kits` | alle Kits | admin |
| `mlgwars.forcemode`, `mlgwars.multiplier` | Modus und Item-Multiplikator | admin |
| `keksturm.addcookies` | Test-Cookies | admin |

---

## 10. Inbetriebnahme und Test

1. Wartungsmodus an. Proxy und eine Lobby laufen, alle Spiel-Tasks stehen auf `minServiceCount 0`.
2. In der Lobby einen NPC anklicken → Linksklick (Schnellsuche):
   - In der Actionbar erscheint „Warteschlange ● … ● 1 wartend ● 0:03“.
   - Nach kurzer Zeit startet ein Service des Tasks, und du wirst verbunden.
3. Rechtsklick auf eine Variante → Serverliste:
   - grün = offen, beitreten
   - orange = läuft, zuschauen
   - grau = startet
4. Mit einem zweiten Account in einer Party testen: Nur der Leader sucht, das Mitglied wird nachgezogen.
5. Leeren Spielserver verlassen → er beendet sich nach `game-idle-minutes`.
6. Nick testen: Auto-Nick an, Spiel betreten → „Dein Nickname ● …“.
7. Wartungsmodus aus.

### Häufige Fehler

| Problem | Ursache |
|---|---|
| Keine Server starten | Task-Name in `CrimxLobby/config.yml` stimmt nicht, oder der Task ist im Wartungsmodus |
| Spielserver bleibt „startet“ | MlgWars, BedWars und Keksturm finden keine vollständige Map des Modus. FIB generiert noch. Log prüfen |
| Bingo-Runde startet nicht | Die Welt wird noch generiert oder wartet auf eine andere Runde (Scoreboard „Biom“). Bei vielen Wartenden `matches.max` nicht erhöhen, sondern mehr Server zulassen |
| Wartelobby-Position nach Neustart weg | `spawns.yml` nicht ins Template kopiert |
| Void-Welt generiert plötzlich Landschaft | Welt ohne CrimxUtils geladen. CrimxUtils fehlt im Template oder die Welt steht nicht in `worlds.yml` |
| Ränge unterschiedlich | LuckPerms nutzt nicht überall dieselbe Datenbank |
| „Die Map wird noch geladen“ beim Join | normal direkt nach dem Start; der Server meldet sich erst danach als betretbar |
| BedWars/Keksturm/MlgWars: „Die Runde konnte nicht geladen werden“ | Keine vollständige Map des Modus oder die Wartelobby fehlt (Spawn in `spawns.yml` und Weltordner im Template). Log prüfen |
| BedWars/Keksturm/MlgWars: Spieler landen nach Rundenende kurz unsichtbar am Spawn der Hauptwelt | normal: Warteraum bis zur Lobby-Weiterleitung; nach 15 s ohne Lobby werden sie gekickt |

---

## 11. Ohne CloudNet: CrimxCloud

CrimxCloud ersetzt CloudNet (Branch `feat/crimx-cloud`, Plan in `docs/roadmap/03-cloud.md`). Ein Controller
startet alle Server als lokale Prozesse auf **einem** Rechner, das Velocity-Plugin `CrimxProxy` verteilt die Spieler.
Die Spiel- und Lobby-Plugins merken keinen Unterschied: das CrimxAPI-Plugin erkennt den Controller selbst
(`network.bridge: auto` in `plugins/CrimxAPI/config.yml`). Die CloudNet-Bridge wird nicht gebraucht.

### 11.1 Controller einrichten

1. Ordner anlegen, z. B. `/opt/crimxcloud`, und `CrimxCloud/build/libs/CrimxCloud-*.jar` hineinlegen.
2. Beispiel-Tasks übernehmen: `CrimxCloud/examples/tasks` und `examples/groups` nach `tasks/` und `groups/` kopieren.
3. Einmal starten (Java 25), am besten in `tmux`/`screen`:
   ```
   cd /opt/crimxcloud && java -jar CrimxCloud-*.jar
   ```
   Es entstehen `config.yml`, `network.yml`, `hub.token`, `forwarding.secret` (beide nur für den Besitzer lesbar) und
   die Ordner `tasks/`, `groups/`, `templates/`, `software/`, `running/`, `static/`, `logs/`. Mit `shutdown` beenden.
4. `config.yml` anpassen:
   ```yaml
   hub: { host: 127.0.0.1, port: 7410 }     # nur lokal, Server und Proxy verbinden sich hierher
   panel: { host: 127.0.0.1, port: 7420 }   # Web-Panel, 0 schaltet es ab
   servers:
     port-start: 30000          # Ports der Paper-Server (nur 127.0.0.1)
     java: ""                   # leer = dieselbe Java wie der Controller
     accept-eula: true          # Minecraft-EULA für alle Paper-Server akzeptieren
     stop-timeout-seconds: 30
   software:
     paper-version: "26.3"
     velocity-version: "4.3.1"
   ```
5. Server-Software:
   - Paper und Velocity lädt der Controller beim ersten Start selbst (neuester **stabiler** Build der Version,
     SHA-256 geprüft). Neuer Build: `software update paper` bzw. `software update velocity [version]`.
   - AdvancedSlimePaper als `software/asp.jar` ablegen.
   - Paper-Jars werden einmal pro Build gepatcht (`software/cache/`), danach starten neue Server ohne Wartezeit.

### 11.2 Templates

Ein Server entsteht aus den Templates seiner Gruppen und seines Tasks, in dieser Reihenfolge (`task info <task>`).
Die Ordner und ihr Inhalt stehen in `CrimxCloud/examples/README.md`. Kurz:

- `templates/global/paper`: CrimxAPI, CrimxUtils, LuckPerms samt Configs (Abschnitte 3 bis 5), **ohne** CloudNet-Bridge
- `templates/global/velocity`: `CrimxProxy-*.jar` und LuckPerms für Velocity
- `templates/lobby/default` und `templates/<spiel>/default`: wie in den Abschnitten 6 und 7

Von CloudNet umziehen: den Inhalt von `local/templates/<Task>/default` nach `templates/<task>/default` kopieren und die
CloudNet-Bridge-Jar entfernen.

Der Controller setzt bei jedem Start selbst: `server.properties` (`server-ip=127.0.0.1`, Port, `online-mode=false`),
`config/paper-global.yml` (Velocity-Forwarding mit dem Secret), `eula.txt` und `crimx-cloud.json` (wer der Server ist).
Diese Dateien gehören nicht ins Template.

Wie bei CloudNet ist der Ordner eines dynamischen Servers nach dem Stoppen weg. Zurück ins Template:
`copy <server> [template]` (ohne Angabe das letzte Template des Tasks; Logs, Caches und erzeugte Dateien bleiben draußen).

### 11.3 Proxy

1. `Proxy` ist statisch (`static/Proxy-1/`) und lauscht auf Port 25565, als einziger Port nach außen.
2. Velocity schreibt `velocity.toml` beim ersten Start. Danach `restart Proxy-1`: Jetzt trägt der Controller
   `bind`, `player-info-forwarding-mode = "MODERN"` und `forwarding-secret-file` ein. Wer will, kopiert die fertige
   `velocity.toml` mit `copy Proxy-1` ins Template.
3. `plugins/crimxproxy/config.yml`: Tab-Header/-Footer, MOTD, maximale Spielerzahl und Texte (MiniMessage).
4. Login und Fallback gehen immer auf die leerste Lobby (Tasks mit `lobby: true`). Server aus der `velocity.toml`
   werden ignoriert.

### 11.4 Bedienung

Konsole, `/cloud <befehl>` am Proxy und die Konsole des Panels kennen dieselben Befehle (`help`):

| Befehl | Wofür |
|---|---|
| `task list\|info\|create\|delete\|set\|template\|group` | Tasks; `task set <task> <einstellung> [wert]`, z. B. `memory 4096`, `min-services 1`, `properties.map Foo` |
| `group list\|create\|delete\|template` | Gruppen mit gemeinsamen Templates |
| `template list\|create` | Template-Ordner |
| `start <task> [anzahl] [property=wert …]` | Server starten |
| `stop <server>\|task:<task>`, `restart`, `kill` | Server stoppen (sauber, nach Timeout Kill), neu starten, sofort beenden |
| `list [task]`, `info <server>` | Übersicht, Details (Zustand, Port, Spieler, MOTD, Properties, PID, Laufzeit) |
| `screen <server>`, `cmd <server> <befehl>` | Konsole eines Servers live (`leave` oder Strg+C zurück), einzelner Befehl |
| `copy <server> [template]` | Ordner zurück ins Template |
| `players [server\|task:x]`, `player <name>` | Spieler im Netzwerk |
| `send <spieler\|server:x\|task:x\|all> <server\|lobby>` | Spieler verschieben |
| `kick <spieler> [grund]`, `alert <nachricht>` | Kicken, Nachricht an alle |
| `maintenance [an\|aus]`, `maintenance task <task> <an\|aus>` | Wartung des Netzwerks bzw. eines Tasks |
| `software list\|update` | Server-Jars |
| `user …` | Konten des Panels (nur Konsole) |
| `shutdown` | erst Spielserver, dann Lobbys, dann Proxy stoppen und beenden |

`min-services` hält der Controller, abgestürzte statische Server startet er mit wachsendem Abstand neu. Stürzt der
Controller selbst ab, beendet er beim nächsten Start die übrig gebliebenen Server.

Ohne Terminal (z. B. als systemd-Dienst) läuft der Controller weiter, gesteuert über Panel und `/cloud`, beendet
wird er mit SIGTERM (fährt alles sauber herunter):
```ini
[Service]
WorkingDirectory=/opt/crimxcloud
ExecStart=/usr/bin/java -jar CrimxCloud-3.0.0-SNAPSHOT.jar
User=crimx
TimeoutStopSec=180
```

### 11.5 Web-Panel

1. In der Konsole ein Konto anlegen: `user create <name> admin` (Passwort mit mindestens 10 Zeichen wird abgefragt).
2. Zweiter Faktor (empfohlen): `user 2fa <name>`, Schlüssel in die Authenticator-App, Code bestätigen.
3. Zugriff, das Panel lauscht nur auf `127.0.0.1`:
   - **SSH-Tunnel:** `ssh -L 7420:127.0.0.1:7420 <user>@<server>`, dann `http://localhost:7420`
   - **Reverse Proxy mit HTTPS**, z. B. Caddy (Zertifikat automatisch, WebSockets gehen durch):
     ```
     cloud.example.de {
         reverse_proxy 127.0.0.1:7420
     }
     ```
4. Rollen: `admin` darf alles, `viewer` nur sehen. Nach 5 Fehlversuchen ist ein Konto 15 Minuten gesperrt
   (`user unlock <name>`). Jede Aktion im Panel steht im Log des Controllers (`logs/controller.log`).

### 11.6 Permissions am Proxy (LuckPerms Velocity)

| Permission | Wofür |
|---|---|
| `crimxcloud.command` | `/cloud` (alle Befehle des Controllers) |
| `crimxcloud.find` | `/find <spieler>` |
| `crimxcloud.alert` | `/alert <nachricht>` |
| `crimxcloud.maintenance` | `/maintenance` |
| `crimxcloud.maintenance.bypass` | Join trotz Wartung |
| `velocity.command.server`, `velocity.command.glist`, `velocity.command.send` | eingebaute Befehle von Velocity |

`/hub` (`/lobby`, `/l`) braucht kein Recht.

### 11.7 Test

1. `maintenance an`, Controller starten: Proxy und Lobby kommen hoch (`list`), beide melden sich beim Hub
   (`list` zeigt `ONLINE`).
2. Joinen: Du landest in der Lobby, `players` zeigt dich. Tab-Header/-Footer zeigt Spieler und Server.
3. Schnellsuche in der Lobby: Der Controller startet einen Spielserver, du wirst verbunden.
4. `stop` auf deinem Spielserver: Du landest wieder in einer Lobby.
5. Freunde, Party, JoinMe, Server-Menüs wie unter CloudNet prüfen.
6. `maintenance aus`.

Läuft alles, fliegt CloudNet raus (`CloudNetBridge`, Abhängigkeit, `softdepend: CloudNet-Bridge`).
