# Setup des Netzwerks – Schritt für Schritt

Diese Anleitung richtet teamcrimxV2 von null ein: Datenbank, das eigene Cloud-System **CrimxCloud**, Proxy, Ränge
und danach jedes Plugin einzeln. CloudNet wird nicht mehr gebraucht.

Gebaut wird mit `./gradlew build`, die Jars liegen danach unter `<Modul>/build/libs/`.

---

## 0. Überblick

```
                 Spieler
                    │ 25565 (einziger offener Port)
             ┌──────▼──────┐
             │   Proxy-1   │  Velocity + CrimxProxy
             └──────┬──────┘
                    │ 127.0.0.1:30000+
     ┌──────────────┼───────────────┐
 ┌───▼────┐    ┌────▼────┐     ┌────▼─────┐
 │Lobby-1 │    │BedWars-1│ ... │Keksturm-1│   Paper / AdvancedSlimePaper + CrimxAPI
 └───┬────┘    └────┬────┘     └────┬─────┘
     └──────────────┼───────────────┘
                    │ ws://127.0.0.1:7410/hub
             ┌──────▼──────┐
             │ CrimxCloud  │  Controller: startet alle Server, Konsole, Web-Panel (127.0.0.1:7420)
             └─────────────┘
                    │
                 MongoDB  (Spielerdaten, Stats, Maps, Queue, Matches, LuckPerms)
```

- Der **Controller** (`CrimxCloud`) läuft auf einem Rechner und startet alle Server dort als eigene Prozesse.
  Er lädt Paper und Velocity selbst herunter, baut jeden Server aus seinen Templates und hält die Mindestanzahl.
- Jeder Server meldet sich über den **Hub** (WebSocket, nur lokal) beim Controller. Das CrimxAPI-Plugin macht das von selbst.
- Das Velocity-Plugin **CrimxProxy** meldet alle Server bei Velocity an, schickt Spieler in die leerste Lobby
  und kümmert sich um Tab-Liste, MOTD, Wartung und `/cloud`.

| Task | Software | Plugins | `min-services` |
|---|---|---|---|
| `Proxy` | Velocity | `CrimxProxy`, LuckPerms (Velocity) | 1 (statisch, Port 25565) |
| `Lobby` | Paper 26.3 | `CrimxAPI`, `CrimxUtils`, LuckPerms, `CrimxLobby` | 1 (oder mehr) |
| `MlgWars` | AdvancedSlimePaper | dazu `MlgWars`, LibsDisguises, FastAsyncWorldEdit | **0** |
| `Bingo` | AdvancedSlimePaper | dazu `Bingo` | **0** |
| `BedWars` | AdvancedSlimePaper | dazu `BedWars` | **0** |
| `ForceItemBattle` | Paper 26.3 | dazu `ForceItemBattle` | **0** |
| `Keksturm` | AdvancedSlimePaper | dazu `Keksturm` | **0** |

Spielserver laufen nicht dauerhaft. Die Warteschlange der Lobby startet sie, sobald jemand ein Spiel sucht, und ein
leerer Server beendet sich nach `game-idle-minutes` von selbst.

Was wo gespeichert wird – wichtig für alles Weitere:

| Daten | Ort | Hinweis |
|---|---|---|
| Spielerdaten, Stats, Coins, Freunde, Party, Clans, Cosmetics, Nicks, Queue, Matches | MongoDB | netzwerkweit, nichts zu kopieren |
| Maps von MlgWars, BedWars, Keksturm (Welt + Positionen) | MongoDB (GridFS) | im Setup-Server eingerichtet, sofort für alle Spielserver da |
| Wartelobbys von BedWars, Keksturm, MlgWars, Bingo | MongoDB (GridFS) | per `lobbyimport`, beim ersten Match automatisch aus dem Template |
| Keksturm-Maschinen | MongoDB | ebenso |
| Lobby-Welt, `plugins/CrimxLobby/spawns.yml` | **Template** `lobby/default` | nach dem Einrichten ins Template kopieren |
| Wartelobby-Welt + `plugins/<Spiel>/spawns.yml` | **Template** des Spiels | nach dem Einrichten ins Template kopieren |
| `plugins/CrimxUtils/worlds.yml` | **Template** | zusammen mit den Welten |
| Configs (`config.yml`) | **Template** | einmal anpassen |
| Tasks, Gruppen, Panel-Konten, Wartung | Ordner des Controllers | `tasks/`, `groups/`, `panel-users.json`, `network.yml` |

Faustregel: **Alles, was in MongoDB liegt, bleibt. Alles, was ein dynamischer Server in seinen eigenen Ordner schreibt,
ist nach dem Stoppen weg**, außer du kopierst es mit `copy <server>` ins Template zurück.

---

## Schnellstart lokal (macOS): CrimxCloud und Lobby

Für den ersten Test reichen MongoDB, Proxy und eine Lobby. Voraussetzungen: Java 25 (`java -version`) und Docker
(Docker Desktop oder OrbStack). Alles Weitere erklären die Abschnitte danach ausführlich.

1. **MongoDB starten** (im Repository):
   ```
   cp .env.example .env          # MONGO_PASSWORD setzen
   docker compose up -d
   docker compose ps             # crimx-mongodb: healthy
   ```
2. **Bauen und verteilen:**
   ```
   ./gradlew deployCloud
   ```
   Legt `run/cloud/CrimxCloud.jar` an und kopiert alle eigenen Plugins in die Templates (`run/` ist von Git
   ausgenommen). LuckPerms für Paper und Velocity wird in `global/paper` bzw. `global/velocity` heruntergeladen.
   `plugins/CrimxAPI/config.yml` und die LuckPerms-Configs bekommen die MongoDB-Zugangsdaten aus `.env` (nur beim
   ersten Mal). Nach jeder Code-Änderung einfach erneut ausführen: alte Jars werden ersetzt, Welten und Configs
   bleiben. Statische Server (der Proxy) bekommen die Jars ihres globalen Templates ebenfalls neu.
3. **Erster Start des Controllers:**
   ```
   cd run/cloud
   java -jar CrimxCloud.jar
   ```
   Er legt Tasks, Gruppe `paper`, `config.yml` und die übrigen Template-Ordner an und lädt Paper und Velocity herunter.
   Der Proxy startet, die Lobby noch nicht („accept-eula is false“). Mit `shutdown` beenden.
4. In `run/cloud/config.yml` `servers.accept-eula: true` setzen (damit akzeptierst du die
   [Minecraft-EULA](https://aka.ms/MinecraftEULA)) und den Controller wieder starten.
5. `list` zeigt `Proxy-1` und `Lobby-1`, beide nach kurzer Zeit `ONLINE`. Beim allerersten Start startet der Proxy
   einmal neu (er schreibt dabei seine `velocity.toml`), das ist gewollt.
6. Im Minecraft-Client mit `localhost` verbinden. Du landest in der Lobby; `players` im Controller zeigt dich.
7. Ränge anlegen und dich zum Admin machen (Abschnitt 4). Danach Lobby einrichten wie in Abschnitt 8.3 und am Ende
   `copy Lobby-1`.
Die Spiele brauchen zusätzlich AdvancedSlimePaper (lädt der Controller selbst, Abschnitt 2.3) und ihre Einrichtung (Abschnitt 9).

---

## 1. Voraussetzungen

1. **Ein Linux-Server** (oder macOS zum Testen) mit genug RAM: Proxy 512 MB, Lobby 2 GB, je Spielserver 3–4 GB
   (Werte pro Task änderbar), dazu etwa 1 GB für den Controller.
2. **Java 25** (`java -version`). Controller und alle Server nutzen dieselbe Java, solange `servers.java` leer ist.
3. **MongoDB** (ab 6.x) auf demselben Rechner oder erreichbar. Ein Replica-Set ist nicht nötig.
   - Am einfachsten mit Docker: `compose.yaml` im Repository (`cp .env.example .env`, Passwort setzen,
     `docker compose up -d`). Der Benutzer aus `.env` darf alle Datenbanken, lauscht nur auf `127.0.0.1`.
   - Sonst selbst installieren und einen Benutzer mit Rechten auf `network` und `luckperms` anlegen.
   - URI: `mongodb://crimx:<passwort>@127.0.0.1:27017/?authSource=admin` (`deployCloud` trägt sie aus `.env` ein).
4. **Firewall:** nach außen nur **25565** (Minecraft). Hub (7410), Panel (7420) und die Server-Ports (ab 30000)
   lauschen nur auf `127.0.0.1`.
5. **Jars bauen und verteilen:** `./gradlew deployCloud -PcloudDir=/opt/crimxcloud` baut alles und legt die Jars
   an die richtige Stelle (ohne `-PcloudDir`: `run/cloud` im Repository). Ältere Versionen derselben Plugins werden
   ersetzt, alles andere in den Templates bleibt. Von Hand wäre es:

   | Jar | Wohin |
   |---|---|
   | `CrimxCloud/build/libs/CrimxCloud-*.jar` | Ordner des Controllers, als `CrimxCloud.jar` |
   | `CrimxProxy/build/libs/CrimxProxy-*.jar` | Template `global/velocity` |
   | `CrimxPaper/build/libs/CrimxAPI-*.jar` | Template `global/paper` (jeder Paper-Server) |
   | `CrimxUtils/build/libs/CrimxUtils-*.jar` | Template `global/paper` |
   | `CrimxLobby/build/libs/CrimxLobby-*.jar` | Template `lobby/default` |
   | `MlgWars`, `Bingo`, `BedWars`, `ForceItemBattle`, `Keksturm` (`<Modul>/build/libs/*.jar`) | Template `<spiel>/default` |
6. **Fremd-Plugins** herunterladen:
   - LuckPerms für Paper **und** für Velocity
   - LibsDisguises und FastAsyncWorldEdit (nur MlgWars)
7. **AdvancedSlimePaper** (Branch `dev/26.3`) als Jar besorgen bzw. selbst bauen. Paper und Velocity lädt der
   Controller selbst.

---

## 2. Controller einrichten

### 2.1 Erster Start

```
./gradlew deployCloud -PcloudDir=/opt/crimxcloud     # im Repository
cd /opt/crimxcloud && java -jar CrimxCloud.jar
```

Beim ersten Start legt der Controller alles an:

| Datei / Ordner | Inhalt |
|---|---|
| `config.yml` | Einstellungen des Controllers (2.2) |
| `network.yml` | Wartungsmodus des Netzwerks |
| `hub.token`, `forwarding.secret` | Schlüssel für Hub und Velocity-Forwarding, nur für den Besitzer lesbar. Nicht weitergeben |
| `tasks/` | die sieben Tasks aus Abschnitt 0, fertig eingestellt |
| `groups/paper.yml` | Gruppe aller Paper-Tasks, bindet das Template `global/paper` ein |
| `templates/` | leere Template-Ordner für alle Tasks (Abschnitt 3) |
| `software/` | heruntergeladene Server-Jars |
| `running/`, `static/` | Ordner der laufenden dynamischen bzw. der statischen Server |
| `logs/` | `controller.log` und ein Log pro Server (`logs/<server>.log`) |

Leere Templates nennt der Controller beim Start („Empty templates …“). Paper-Server startet er erst, wenn
`servers.accept-eula: true` gesetzt ist. Also nach dem ersten Start mit `shutdown` beenden, Abschnitt 2.2 bis 6
erledigen und neu starten.

### 2.2 `config.yml`

```yaml
hub:
  host: 127.0.0.1
  port: 7410               # Server und Proxy verbinden sich hierher
panel:
  host: 127.0.0.1
  port: 7420               # Web-Panel, 0 schaltet es ab
servers:
  port-start: 30000        # Ports der Paper-Server (nur 127.0.0.1)
  java: ""                 # leer = dieselbe Java wie der Controller
  accept-eula: true        # Minecraft-EULA für alle Paper-Server akzeptieren (sonst stoppen sie sofort)
  max-parallel-starts: 3   # so viele Server starten gleichzeitig, weitere warten, bis einer bereit ist
  start-timeout-seconds: 300  # nicht bereit nach dieser Zeit = hängt, wird beendet (0 = nie)
  stop-timeout-seconds: 30    # nach dieser Zeit wird ein stoppender Server hart beendet
  paper-flags: [ ... ]     # JVM-Flags (Aikar-Flags + Compact Object Headers), nur bei Bedarf ändern
  velocity-flags: [ ... ]
software:
  paper-version: "26.3"
  velocity-version: "4.3.1"
  asp-version: "26.3"        # Minecraft-Version für AdvancedSlimePaper
  asp-branch: ""             # leer = wie die InfernalSuite-Seite: main, sonst paper_upstream, sonst develop
  update-check-hours: 6      # so oft nach neuen Builds schauen (0 = nur mit 'software update')
  keep-builds: 3             # so viele Builds pro Software behalten
```

Neue Optionen schreibt der Controller bei jedem Start mit ihrem Standardwert dazu.

### 2.3 Server-Software

- **Paper und Velocity:** lädt der Controller beim ersten Bedarf selbst (neuester **stabiler** Build der Version
  aus der Config, SHA-256 geprüft). Paper wird einmal pro Build vorbereitet (`software/cache/`), danach starten
  neue Server ohne Wartezeit. Neuer Build: `software update paper` bzw. `software update velocity [version]`.
- **AdvancedSlimePaper:** lädt der Controller ebenfalls selbst, aus der Build-API von InfernalSuite
  (`api.infernalsuite.com`, SHA-256 geprüft). Für 26.3 gibt es keinen `main`-Branch, automatisch wird also
  `paper_upstream` genommen; einen anderen Branch (z. B. `dev/26.3`) setzt `software.asp-branch`.
  ASP-Builds sind Entwicklungsstände, es gibt dort keine Kennzeichnung als stabil.
  Einen bestimmten Build festhalten: die Jar als `software/asp.jar` ablegen, dann lädt der Controller für ASP nichts.
  Neuer Build von Hand: `software update asp [version]`.
- **Automatische Updates:** alle `update-check-hours` (zuerst 10 min nach dem Start) schaut der Controller für
  jede Software, die ein Task nutzt, nach einem neuen Build und lädt ihn. Neu gestartete Server nutzen ihn,
  laufende behalten ihren. Ältere Builds über `keep-builds` hinaus werden mit ihrem Cache gelöscht, außer ein
  Server läuft noch darauf. Von Hand: `software check`.
- `software list` zeigt Versionen, Einstellungen und was installiert ist.

### 2.4 Dauerhaft betreiben

Zum Einrichten reicht `tmux`/`screen`. Für den Betrieb als systemd-Dienst (ohne Terminal läuft der Controller
weiter und wird über Panel und `/cloud` gesteuert; SIGTERM fährt alles sauber herunter):

```ini
# /etc/systemd/system/crimxcloud.service
[Unit]
Description=CrimxCloud
After=network.target mongod.service

[Service]
WorkingDirectory=/opt/crimxcloud
ExecStart=/usr/bin/java -jar CrimxCloud.jar
User=crimx
TimeoutStopSec=180
Restart=on-failure

[Install]
WantedBy=multi-user.target
```

Stürzt der Controller ab, beendet er beim nächsten Start die übrig gebliebenen Server (`.crimx-cloud.pid`).

### 2.5 Tasks

Ein Task ist eine YAML-Datei in `tasks/`. Ändern per Datei (danach Controller neu starten) oder live mit
`task set <task> <einstellung> [wert]`:

```yaml
software: asp              # paper | asp | velocity
memory: 3072               # MB, -Xms und -Xmx
jvm-flags: []              # zusätzlich zu den Flags aus config.yml
templates: [bedwars/default]
groups: [paper]            # Templates der Gruppen kommen vor denen des Tasks
min-services: 0            # so viele hält der Controller immer am Laufen
max-services: -1           # -1 = unbegrenzt
static: false              # true: fester Ordner unter static/, bleibt erhalten
lobby: false               # true: Spieler loggen sich hier ein und landen nach Runden hier
maintenance: false         # nur Spieler mit crimxcloud.maintenance.bypass kommen auf diese Server
port: 0                    # 0 = automatisch ab port-start
properties: {}             # Start-Properties jedes Servers, z. B. { map: Foo }
```

Die Task-Namen stehen auch in den Configs der Plugins (`lobby-task`, `mlgwars.task`, … in der Lobby-Config).
Wer andere Namen wählt, passt sie dort an.

---

## 3. Templates

Ein Server entsteht aus den Templates seiner Gruppen und seines Tasks, in dieser Reihenfolge (`task info <task>`
zeigt sie). Spätere Templates überschreiben frühere Dateien. Die eigenen Jars (Crimx…, Spiele) und die CrimxAPI-Config
legt `./gradlew deployCloud` hinein, ebenso LuckPerms samt Config; übrige Fremd-Plugins (LibsDisguises, FAWE), Welten
und weitere Configs kommen von Hand dazu.

```
templates/
├── global/
│   ├── paper/              jeder Paper-Server (Gruppe "paper")
│   │   └── plugins/
│   │       ├── CrimxAPI-*.jar      + CrimxAPI/config.yml     (Abschnitt 5)
│   │       ├── CrimxUtils-*.jar
│   │       └── LuckPerms-*.jar     + LuckPerms/config.yml    (Abschnitt 4)
│   └── velocity/           der Proxy
│       └── plugins/
│           ├── CrimxProxy-*.jar    + crimxproxy/config.yml   (Abschnitt 6)
│           └── LuckPerms-Velocity-*.jar + luckperms/config.yml
├── proxy/default/          optional: velocity.toml, weitere Proxy-Configs
├── lobby/default/          CrimxLobby-*.jar, Lobby-Welt, plugins/CrimxLobby/, plugins/CrimxUtils/worlds.yml
├── mlgwars/default/        MlgWars-*.jar, LibsDisguises, FAWE, Wartelobby-Welt, plugins/MlgWars/
├── bingo/default/          Bingo-*.jar, Wartelobby-Welt, plugins/Bingo/ (inkl. textures/)
├── bedwars/default/        BedWars-*.jar, Wartelobby-Welt, plugins/BedWars/
├── forceitembattle/default/ ForceItemBattle-*.jar, Wartelobby-Welt, plugins/ForceItemBattle/
└── keksturm/default/       Keksturm-*.jar, Wartelobby-Welt, plugins/Keksturm/
```

Der Controller setzt bei jedem Start selbst, diese Dateien gehören **nicht** ins Template:

- `server.properties`: `server-ip=127.0.0.1`, Port, `online-mode=false` (der Proxy prüft die Accounts)
- `config/paper-global.yml`: Velocity-Forwarding mit dem Secret
- `eula.txt` (wenn `accept-eula: true`), `crimx-cloud.json` (wer der Server ist)
- beim Proxy in `velocity.toml`: `bind`, `player-info-forwarding-mode = "MODERN"`, `forwarding-secret-file`

Zurück ins Template: `copy <server> [template]` (ohne Angabe das letzte Template des Tasks; Logs, Caches und
erzeugte Dateien bleiben draußen). Was der Server aus seinen anderen Templates hat (z. B. die Jars und Plugin-Ordner aus
`global/paper`), kopiert `copy` nur, wenn das Ziel-Template es schon enthält, sonst würde die Kopie spätere Updates
überdecken. Neue Template-Ordner: `template create <präfix>/<name>`.

---

## 4. LuckPerms

1. `./gradlew deployCloud` lädt LuckPerms (Version in `gradle/libs.versions.toml`, `luckperms-plugin`/`luckperms-build`)
   nach `templates/global/paper/plugins/` und `templates/global/velocity/plugins/` und schreibt beim ersten Mal die
   Configs (`LuckPerms/config.yml` bzw. auf Velocity `luckperms/config.yml`). Alle Instanzen nutzen dieselbe Datenbank,
   damit Ränge überall gleich sind; fehlende Einträge behalten die Standardwerte von LuckPerms:
   ```yaml
   server: global
   storage-method: mongodb
   data:
     database: luckperms
     mongodb-connection-uri: "mongodb://crimx:<passwort>@127.0.0.1:27017/?authSource=admin"
   messaging-service: pluginmsg      # Rangänderungen sofort auf allen Servern (über den Proxy)
   ```
2. Ränge: `admin`, `vip` und `default` (Anzeige „Spieler“). Prefix, dunkelgrauer Punkt, Name in der Farbe des Rangs:
   `Admin ● Felix`. Der Prefix ist MiniMessage oder `&`-Codes, `RankService` versteht beides; die letzte Farbe des
   Prefixes ist die Farbe des Namens. Das Gewicht sortiert die Tab-Liste. Einmal in der Konsole eines Paper-Servers
   (vom Controller aus mit `cmd Lobby-1 …`, am Proxy heißt der Befehl `lpv`):
   ```
   lp creategroup admin
   lp creategroup vip
   lp group default setweight 1
   lp group vip setweight 50
   lp group admin setweight 100
   lp group default meta setprefix 1 "<gray>Spieler <dark_gray>● <gray>"
   lp group vip meta setprefix 50 "<gold>VIP <dark_gray>● <gold>"
   lp group admin meta setprefix 100 "<dark_red>Admin <dark_gray>● <dark_red>"
   lp group vip parent add default
   lp group admin parent add vip
   lp group admin permission set * true
   lp group vip permission set crimxapi.nick true
   lp group vip permission set crimxapi.joinme.bypass true
   lp group vip permission set crimxlobby.vip true
   lp group vip permission set bedwars.mapvote true
   lp group vip permission set keksturm.mapvote true
   lp group vip permission set mlgwars.mapvote true
   lp group vip permission set bedwars.start true
   lp group vip permission set bingo.start true
   lp group vip permission set forceitembattle.start true
   lp group vip permission set keksturm.start true
   lp group vip permission set mlgwars.start true
   ```
3. Weitere Permissions siehe Abschnitt 11. Den ersten Admin (nachdem er einmal online war):
   `cmd Lobby-1 lp user <name> parent add admin`.

---

## 5. CrimxAPI – auf jeden Paper-Server

`CrimxAPI-*.jar` liegt in `templates/global/paper/plugins/`, dazu `plugins/CrimxAPI/config.yml`:

```yaml
mongodb:
  uri: "mongodb://crimx:<passwort>@127.0.0.1:27017/?authSource=admin"
  database: "network"
lobby-tasks: []          # Lobbys kommen aus den Tasks (lobby: true), hier nur zusätzliche
setup-idle-minutes: 10   # Setup-Server beenden sich so lange nach dem letzten Spieler
game-idle-minutes: 5     # leere, wartende Spielserver beenden sich
disable-advancements: true   # keine Advancements und Rezept-Meldungen (Rezeptbuch bleibt leer)
nick:                    # Wortlisten für generierte Nicknames
  number-chance: 60
  first-words: [ ... ]
  second-words: [ ... ]
```

Das Plugin verbindet sich von selbst mit dem Controller, der den Server gestartet hat. Ein Server, der **nicht**
über CrimxCloud gestartet wurde, schaltet das Plugin mit einer Fehlermeldung ab.

Ein Server zählt als „startet“, bis er fertig geladen hat, und meldet sich erst dann als online. Beendet er sich
selbst (Rundenende, leer), sagt er das dem Controller vorher; das gilt nicht als Absturz.

---

## 6. Proxy

1. `templates/global/velocity/plugins/`: `CrimxProxy-*.jar` und LuckPerms für Velocity (Abschnitt 4).
2. Der Task `Proxy` ist statisch (`static/Proxy-1/`, Port 25565). Velocity schreibt `velocity.toml` beim ersten
   Start; der Controller startet den Proxy danach **einmal von selbst neu** und trägt Bind, Forwarding und Secret
   ein. Danach ist `velocity.toml` in `static/Proxy-1/` dauerhaft, Änderungen dort bleiben erhalten.
3. `plugins/crimxproxy/config.yml` (entsteht beim ersten Start, danach mit `copy Proxy-1 global/velocity`
   ins Template übernehmen oder direkt in `static/Proxy-1/` bearbeiten): Tab-Header/-Footer, MOTD, maximale
   Spielerzahl und Texte, alles in MiniMessage.
4. Login und Fallback gehen immer auf die leerste bereite Lobby (Tasks mit `lobby: true`). Server aus der
   `velocity.toml` werden ignoriert, alle Server kommen vom Controller.
5. Befehle am Proxy: `/hub` (`/lobby`, `/l`), `/find <spieler>`, `/alert <nachricht>`, `/maintenance`,
   `/cloud <befehl>` (alle Befehle des Controllers, Abschnitt 12).

---

## 7. CrimxUtils – Welten verwalten

`CrimxUtils-*.jar` liegt in `templates/global/paper/plugins/`. Befehle (`crimxutils.world`):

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

Welten und `plugins/CrimxUtils/worlds.yml` gehören ins Template des jeweiligen Tasks.

---

## 8. Lobby einrichten

### 8.1 Template `lobby/default`

```
plugins/CrimxLobby-*.jar
plugins/CrimxLobby/config.yml     (entsteht beim ersten Start)
```

CrimxAPI, CrimxUtils und LuckPerms kommen über die Gruppe `paper` aus `global/paper`.

### 8.2 Config `plugins/CrimxLobby/config.yml`

- `lobby-task: Lobby` (Lobby-Switcher)
- `quickjoin:`
  - `start-timeout` (Wartezeit für `/setupserver`)
  - `start-grace` (Abstand zwischen zwei Serverstarts derselben Variante)
  - `queue-timeout` (maximale Wartezeit in der Warteschlange)
- Pro Spiel:
  - `task` muss genau dem Task-Namen entsprechen.
  - Varianten in der Lobby: `bingo.sizes`, `bedwars.modes`, `forceitembattle.sizes`, `keksturm.variants`.
  - Optional `npc-skin` (texture + signature).
- `actionbar`: rotierende Texte in MiniMessage.

### 8.3 Welt und Positionen

Die Lobby ist dynamisch: Alles, was du einrichtest, muss am Ende mit `copy` ins Template.

1. `maintenance an`, Controller läuft, `Lobby-1` ist online (`list`). Als Admin joinen.
2. Welt anlegen oder übernehmen:
   - neu: `/world create lobby void`, dann `/world tp lobby` und bauen bzw. mit FAWE einfügen
   - alt: Weltordner nach `templates/lobby/default/` legen, `restart Lobby-1`, dann `/world load <ordner>`
3. `/world setspawn` an der Stelle, an der neue Spieler erscheinen sollen.
4. `/setup` öffnen und alle **roten** Einträge setzen:
   - **Allgemein:** `Spawn`
   - **NPCs:** Coinshop, Selbsthilfezentrale, MlgWars, Bingo, BedWars, ForceItemBattle, Keksturm (sie erscheinen sofort)
   - **Navigator-Ziele:** wohin der Kompass teleportiert
   - Bedienung: Linksklick setzt, Rechtsklick teleportiert, Shift-Rechtsklick entfernt.
   - „Markierungen“ zeigt alle Positionen schwebend an, der rote/grüne Knopf listet, was noch fehlt.
5. Ist die Lobby-Welt nicht die Hauptwelt: `/world autoload lobby an` (Standard bei `create`/`load`).
6. **Ins Template kopieren:** `copy Lobby-1` (Welt, `plugins/CrimxLobby/spawns.yml`, `plugins/CrimxUtils/worlds.yml`).
7. `restart Lobby-1` und prüfen: Spawn, NPCs, Navigator, Scoreboard.

---

## 9. Spielserver einrichten

Für jedes Spiel gilt derselbe Ablauf:

1. **Template** `<spiel>/default` befüllen: Jar des Spiels (MlgWars zusätzlich LibsDisguises und FAWE).
2. **Config** des Spiels prüfen (`plugins/<Spiel>/config.yml`, `lobby-task: Lobby`). Fehlt sie, entsteht sie beim
   ersten Start; dann aus dem Setup-Server mit `copy` übernehmen.
3. In der Lobby **`/setupserver <spiel>`** (`crimxlobby.setupserver`).
   - Der Controller startet einen Server des Tasks im Setup-Modus; du wirst verbunden, sobald er bereit ist.
   - Der QuickJoin nutzt diesen Server nie. Leer beendet er sich nach `setup-idle-minutes`.
   - Alternativ in der Konsole: `start <Task> 1 setup=true`.
4. **Wartelobby** einrichten (eigene Welt) und Maps einrichten (siehe unten).
5. **Ins Template kopieren**, solange der Setup-Server läuft: `copy <Server>` (z. B. `copy BedWars-1`).
   Wartelobby-Welt, `plugins/<Spiel>/spawns.yml`, ggf. `plugins/CrimxUtils/worlds.yml`.
   Maps von MlgWars, BedWars und Keksturm liegen in MongoDB und müssen nicht kopiert werden.
6. In der Lobby über den NPC eine Runde testen.

**Map-Ordner zum Importieren:** die alten Weltordner vor `/setupserver` nach `templates/<spiel>/default/` legen.
Nach dem Import liegen sie in MongoDB und können wieder aus dem Template raus.

### 9.1 MlgWars (AdvancedSlimePaper)

- `/setupserver mlgwars` startet als Setup-Server (alternativ `setup-server: true`); `/setup` geht nur dort.
- Wartelobby: `/setup setlobby`, `/setup settop <1-3>` (Top-3-NPCs), danach `/setup lobbyimport` (Bucket
  `mlgwars_lobby`; beim ersten Match passiert das automatisch aus dem Ordner aus `spawns.yml`).
- **Mehrere Runden pro Server** wie bei BedWars (9.3): Config `matches` (`max: 4`, `recycle-after: 20`, …), `/match`.
  Solo/Team kommt von der QuickJoin, `default-mode` gilt für direkt verbundene Spieler.
- Maps:
  - `/setup import <ordner> <map> <größe>` übernimmt einen Weltordner nach MongoDB.
  - `/setup migrate` übernimmt alle alten `plugins/MlgWars/maps/*.yml` samt Weltordnern.
  - `/setup create`, `/setup edit <map>` und darin `setspawn`, `setspectator`, `setloc loc1|loc2`, `setmiddle middle1|middle2`.
  - `/setup list` zeigt die Maps; unvollständige werden nie gespielt.
- Config: `forcemap.allow-smaller-maps`, `map-vote.options`, `default-mode`, `matches`.
- Map-Änderungen nutzen erst Spielserver, die danach starten (jeder liest die Maps beim ersten Match).

### 9.2 Bingo (AdvancedSlimePaper)

- `/setupserver bingo` startet als Setup-Server (alternativ `setup-server: true`); `/setup` geht nur dort.
- Wartelobby: `/setup setlobby`, `/setup settop <1-3>`, danach `/setup lobbyimport` (Bucket `bingo_lobby`; beim
  ersten Match passiert das automatisch aus dem Ordner aus `spawns.yml`).
- **Mehrere Runden pro Server** (9.3): Config `matches` (`max: 2`, `recycle-after: 20`, …), `/match`. Die Größe kommt
  von der QuickJoin (`bingo-<größe>`), `default-size` gilt für direkt verbundene Spieler.
- Jede Runde erzeugt ihre eigene Welt und generiert sie vor. Es läuft immer nur eine Vorgenerierung, weitere Runden
  warten (Scoreboard „Warteschlange“). Der Countdown startet erst, wenn die Welt fertig ist.
- Nether und End sind gesperrt, weil sich alle Runden eines Servers die Dimensionen teilen würden.
- Wer eine laufende Runde verlässt, kommt mit Team und Inventar zurück.
- Beim ersten Start lädt Bingo die Item-Texturen nach `plugins/Bingo/textures/<version>/`. **Diesen Ordner mit
  `copy` ins Template übernehmen**, sonst lädt jeder Server sie neu.
- Config: `default-size`, `matches`, `world` (`radius`, `biome-scale`, `parallel-chunks`), `events`, `coins`.

### 9.3 BedWars (AdvancedSlimePaper)

- `/setupserver bedwars` startet als Setup-Server; alternativ `setup-server: true` in der Config.
- Wartelobby: `/bw setup lobby`, `/bw setup top <1-3>`, danach `/bw setup lobbyimport`.
- Maps:
  1. `/bw setup import <ordner> <map>` (Weltordner nach MongoDB)
  2. `/bw setup create <map> <modus>` (oder `edit <map>`)
  3. Mit den Hotbar-Werkzeugen Spielbereich, Spawns, Betten, Shops und Spawner setzen. `/bw setup team <farbe|global>`,
     `spec`, `builder <name>`, `undo`, `info` helfen dabei.
  4. `/bw setup save`: Nur vollständige Maps werden für Spielserver freigegeben.
- Config: `default-mode`, `lobby-countdown`, `map-vote.options`, `coins`, `matches`.

**Mehrere Runden pro Server (Matches):** Ein BedWars-Server spielt bis zu `matches.max` (Standard 4) Runden
gleichzeitig. Jede Runde heißt für Spieler wie ein eigener Server (`BedWars-12`) und hat eine eigene Kopie der
Wartelobby und der Map; Spieler anderer Runden sind unsichtbar, Chat und Meldungen bleiben in der Runde.

- **Wartelobby:** Beim ersten Match übernimmt der Server den Weltordner aus `spawns.yml` automatisch nach MongoDB.
  Den Ordner und `spawns.yml` also im Template lassen. Auf einem Spielserver geht der Import auch mit `/match lobby import`.
- **Config `matches`:** `max` (gleichzeitige Runden), `min-tps` (darunter keine neuen Runden), `recycle-after` /
  `recycle-hours` (danach nimmt der Server keine neuen Runden mehr an und beendet sich nach der letzten),
  `empty-close-seconds` (leere Runde wird geschlossen).
- **`/match`** (`crimxapi.match.admin`): `list`, `tp <Match>`, `max <Anzahl>`, `drain`, `lobby import`.
- `min-services` bleibt 0: Die QuickJoin legt Runden auf laufenden Servern mit freier Kapazität an und startet nur
  dann einen neuen Server, wenn keiner mehr Platz hat.

### 9.4 ForceItemBattle (Paper, Paper-Plugin)

- Das Template enthält die **Wartelobby-Welt**, aber **nicht** `world`, `world_nether`, `world_the_end`. Die
  Spielwelt wird bei jedem Start mit kleineren Biomen (`world.biome-size`) neu erzeugt.
- `/setupserver forceitembattle` startet mit aktivem `/setup`-Modus. Wartelobby: `/setup setlobby`, `/setup settop <1-3>`.
- Config: `default-size`, `duration.options` (Voting der Spielzeit), `jokers`, `resource-pack.url`/`sha1`.
- Eigene Größen startet ein Admin in der Lobby mit `/forceitembattle <Teams> <Spieler>`.
- Eine Runde pro Server; nach der Runde beendet sich der Server, der nächste startet frisch.

### 9.5 Keksturm (AdvancedSlimePaper)

- `/setupserver keksturm` startet als Setup-Server; alternativ `setup-server: true`.
- Wartelobby: `/kt setup lobby`, `/kt setup top <1-3>`, danach `/kt setup lobbyimport`.
- **Mehrere Runden pro Server** wie bei BedWars (9.3).
- **Maschinen** einmalig (auf einer beliebigen Map): bauen, mit dem Auswahl-Werkzeug markieren, `/kt setup machine <typ>`.
- **Maps:**
  1. `/kt setup import <ordner> <map>`
  2. `/kt setup create <map> <variante>` (oder `edit <map>`)
  3. Mit der Hotbar setzen: Auswahl (Sneak-Rechtsklick: Spielbereich, Mitte, Regenbereich, Maschinenfläche oder
     Maschine), Spawn, NPC, Lehrling, Spectator, Anzeige, Team wechseln
  4. Turm: Blöcke mit dem Markierungsblock (`setup.tower-marker`) bauen und einen davon mit dem Turm-Werkzeug
     abbauen. Alle Türme brauchen gleich viele Blöcke.
  5. `/kt setup info` zeigt, was fehlt. `/kt setup save` speichert, freigegeben werden nur vollständige Maps.
- Config: alle Zahlen (Preise, Maschinen, Upgrades, Regen, Tipps). Als Annahme markierte Werte noch prüfen.

---

## 10. Nick-System und Skin-Pool

1. Spieler mit `crimxapi.nick` sehen in der Lobby auf Slot 4 „Auto-Nick“. Ist er an, bekommen sie auf jedem
   Spielserver einen generierten Namen und einen Skin aus dem Pool.
2. Skin-Pool füllen (`crimxapi.nick.admin`), auf einem beliebigen Server:
   ```
   /nickskin add <spieler>     Skin eines Online-Spielers oder per Name nachschlagen
   /nickskin count
   /nickskin clear
   ```
   Ohne Skins im Pool bekommen genickte Spieler den Standardskin.
3. `crimxapi.nick.see` sieht den echten Rang und Namen; `/nicklist` zeigt genickte Spieler.

---

## 11. Permissions (Vorschlag)

### Paper-Server

| Permission | Wofür | Vorschlag |
|---|---|---|
| `crimxapi.nick` | Auto-Nick in Spielen | vip |
| `crimxapi.nick.see` | echte Namen genickter Spieler, `/nicklist` | admin |
| `crimxapi.nick.admin` | `/nickskin` | admin |
| `crimxapi.coins` | `/coins` für andere | admin |
| `crimxapi.joinme.bypass` | `/joinme` ohne Wartezeit | vip |
| `crimxapi.friend.forcejump` | zu Freunden springen trotz Einstellung | admin |
| `crimxapi.cosmetic.debug` | `/cosmeticdebug` | admin |
| `crimxapi.match.admin` | `/match` (Runden eines Match-Servers) | admin |
| `crimxlobby.vip` | VIP-Sichtbarkeit beim Player-Hider | vip |
| `crimxlobby.build` | `/build` | builder |
| `crimxlobby.setup` | `/setup` der Lobby | admin |
| `crimxlobby.setupserver` | `/setupserver` | admin, builder |
| `crimxlobby.forceitembattle.custom` | eigene FIB-Größen | admin |
| `crimxutils.world` | `/world` | admin, builder |
| `bedwars.mapvote`, `keksturm.mapvote`, `mlgwars.mapvote` | Map-Voting in der Wartelobby | vip |
| `bedwars.forcemap`, `keksturm.forcemap`, `mlgwars.forcemap` | Forcemap | admin |
| `bedwars.start`, `bingo.start`, `forceitembattle.start`, `keksturm.start`, `mlgwars.start` | `/start` | vip oder admin |
| `bedwars.start.test`, `bingo.start.test`, `forceitembattle.start.test`, `keksturm.start.test`, `mlgwars.start.test` | Testrunde allein: `/start test` in der Wartelobby, Shift-Klick auf eine Variante im NPC-Menü der Lobby | admin |
| `bedwars.setup`, `bingo.setup`, `forceitembattle.setup`, `keksturm.setup`, `mlgwars.setup` | Setup der Spiele | builder |
| `bingo.settings`, `bingo.force`, `bingo.skipitem` | Bingo-Einstellungen | admin |
| `forceitembattle.settings`, `forceitembattle.force` | FIB-Einstellungen, Spielzeit festlegen | admin |
| `mlgwars.kits` | alle Kits | admin |
| `mlgwars.forcemode`, `mlgwars.multiplier` | Modus und Item-Multiplikator | admin |
| `keksturm.addcookies` | Test-Cookies | admin |

### Proxy (LuckPerms Velocity, `lpv`)

| Permission | Wofür | Vorschlag |
|---|---|---|
| `crimxcloud.command` | `/cloud` (alle Befehle des Controllers) | admin |
| `crimxcloud.find` | `/find <spieler>` | admin, builder |
| `crimxcloud.alert` | `/alert <nachricht>` | admin |
| `crimxcloud.maintenance` | `/maintenance` | admin |
| `crimxcloud.maintenance.bypass` | Join trotz Wartung | admin, builder |
| `velocity.command.server`, `velocity.command.glist`, `velocity.command.send` | eingebaute Befehle von Velocity | admin |

`/hub` (`/lobby`, `/l`) braucht kein Recht.

---

## 12. Bedienung des Controllers

Konsole, `/cloud <befehl>` am Proxy und die Konsole des Panels kennen dieselben Befehle (`help`, Tab vervollständigt):

| Befehl | Wofür |
|---|---|
| `task list\|info\|create\|delete\|set\|template\|group` | Tasks; `task create <name> <paper\|asp\|velocity> [mb]`, `task set <task> <einstellung> [wert]`, z. B. `memory 4096`, `min-services 1`, `properties.map Foo` |
| `group list\|create\|delete\|template` | Gruppen mit gemeinsamen Templates |
| `template list\|create <präfix>/<name>` | Template-Ordner |
| `start <task> [anzahl] [property=wert …]` | Server starten |
| `stop <server>\|task:<task>`, `restart`, `kill` | sauber stoppen (nach Timeout hart), neu starten, sofort beenden |
| `list [task]`, `info <server>` | Übersicht, Details (Zustand, Port, Spieler, MOTD, Properties, PID, Laufzeit) |
| `screen <server>`, `cmd <server> <befehl>` | Konsole eines Servers live (`leave` oder Strg+C zurück), einzelner Befehl |
| `copy <server> [template]` | Ordner zurück ins Template |
| `players [server\|task:x]`, `player <name>` | Spieler im Netzwerk |
| `send <spieler\|server:x\|task:x\|all> <server\|lobby>` | Spieler verschieben |
| `kick <spieler> [grund]`, `alert <nachricht>` | kicken, Nachricht an alle |
| `maintenance [an\|aus]`, `maintenance task <task> <an\|aus>` | Wartung des Netzwerks bzw. eines Tasks |
| `software list\|update` | Server-Jars |
| `user list\|create\|delete\|password\|role\|2fa\|unlock` | Konten des Panels (nur Konsole) |
| `shutdown` | erst Spielserver, dann Lobbys, dann Proxy stoppen und beenden |

Zustände in `list`: `PREPARED` (angelegt, nicht gestartet), `STARTING` (startet oder wartet auf einen Startplatz),
`ONLINE` (fertig geladen, nimmt Spieler an), `STOPPING`.

Verhalten:

- `min-services` hält der Controller. Ein Server, der kurz nach dem Start abstürzt, bremst weitere Starts seines
  Tasks (wachsender Abstand bis 5 Minuten).
- Es starten höchstens `max-parallel-starts` Server gleichzeitig, damit ein voller Netzwerkstart oder eine lange
  Warteschlange den Rechner nicht lahmlegt.
- Ein Server, der nach `start-timeout-seconds` nicht bereit ist, wird beendet (Log in `logs/<server>.log`).
- Beendet sich ein Server selbst (Rundenende, leer, `/stop`), ist das kein Absturz.

---

## 13. Web-Panel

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
4. Das Panel zeigt Server, Spieler und Tasks live, Logs der Server, Start/Stopp/Neustart, Befehle, Wartung und Alerts.
5. Rollen: `admin` darf alles, `viewer` nur sehen. Nach 5 Fehlversuchen ist ein Konto 15 Minuten gesperrt
   (`user unlock <name>`). Jede Aktion im Panel steht in `logs/controller.log`.

---

## 14. Inbetriebnahme und Test

Reihenfolge beim ersten Mal:

1. MongoDB läuft, `./gradlew deployCloud` ausgeführt (Abschnitt 1).
2. Controller einmal starten und mit `shutdown` beenden (2.1), `config.yml` anpassen (2.2).
3. Fremd-Plugins und Configs in die Templates (Abschnitte 3 bis 6).
4. Controller starten. In `network.yml` bzw. mit `maintenance an` die Wartung einschalten.
5. `list`: `Proxy-1` und `Lobby-1` gehen über `STARTING` auf `ONLINE`. Beim allerersten Start startet der Proxy
   einmal neu (velocity.toml), das ist gewollt.
6. Ersten Admin eintragen: `cmd Lobby-1 lp user <name> parent add admin` und am Proxy
   `cmd Proxy-1 lpv user <name> permission set crimxcloud.maintenance.bypass true`.
7. Joinen. Lobby einrichten (8.3), dann die Spiele (9).

Test der Systeme:

| # | Test | Erwartet |
|---|---|---|
| 1 | Join | Lobby, `players` im Controller zeigt dich, Tab-Header/-Footer mit Spielern und Servern |
| 2 | `start Lobby` | `Lobby-2` startet; Lobby-Switcher zeigt beide; neue Spieler landen in der leereren |
| 3 | NPC → Linksklick (Schnellsuche) | Actionbar „Warteschlange ● … ● 1 wartend“, der Controller startet einen Server des Tasks (`list`: `STARTING` → `ONLINE`), du wirst verbunden |
| 4 | NPC → Rechtsklick | Server-/Match-Menü: grün offen, orange läuft (zuschauen), grau startet |
| 5 | Party mit zweitem Account | nur der Leader sucht, das Mitglied wird nachgezogen und landet im selben Team |
| 6 | Runde zu Ende spielen | Coins und Stats, danach zurück in eine Lobby. Match-Server spielt weiter bzw. FIB-Server beendet sich, `list` zeigt keinen Absturz |
| 7 | Leeren Spielserver verlassen | beendet sich nach `game-idle-minutes`, Log: „stopped“ statt „exited unexpectedly“ |
| 8 | Freunde, JoinMe, `/find` | Online-Status und Server stimmen, Nachsprung funktioniert |
| 9 | `/setupserver bedwars` | Setup-Server startet, du wirst verbunden, sobald er bereit ist |
| 10 | Auto-Nick | „Dein Nickname ● …“ auf dem Spielserver |
| 11 | `stop Lobby-1` mit Spielern | Spieler wechseln in eine andere Lobby (bzw. werden gekickt, wenn es keine gibt) |
| 12 | `kill <Spielserver>` | `list` meldet den Absturz, Spieler landen in der Lobby, die Queue startet bei Bedarf einen neuen |
| 13 | `maintenance task BedWars an` | BedWars nur noch mit Bypass betretbar |
| 14 | Controller `shutdown` | Spielserver, dann Lobbys, dann Proxy stoppen; beim nächsten Start alles wieder da |

Danach `maintenance aus`.

### Häufige Fehler

| Problem | Ursache |
|---|---|
| Paper-Server starten nicht, Log: „accept-eula is false“ | `servers.accept-eula: true` in der `config.yml` des Controllers setzen, Controller neu starten |
| Server stoppt sofort nach dem Start | `screen <server>` bzw. `logs/<server>.log`; weitere Starts des Tasks kommen mit wachsendem Abstand |
| „Exception authenticating“ / MongoDB-Timeout im Log | `mongodb.uri` in `templates/global/paper/plugins/CrimxAPI/config.yml` falsch oder MongoDB läuft nicht (`docker compose ps`) |
| Log: „This server was not started by CrimxCloud“, CrimxAPI aus | Server von Hand gestartet; Server nur über den Controller starten |
| Server hängt in `STARTING` und wird nach 5 min beendet | Fehler beim Laden eines Plugins oder der Welt; `logs/<server>.log` bzw. `screen <server>` |
| AdvancedSlimePaper-Tasks starten nicht | Download fehlgeschlagen (`logs/controller.log`): keine Builds für `asp-version` oder `asp-branch` gibt es nicht; zur Not eine Jar als `software/asp.jar` ablegen |
| Login: „Gerade ist keine Lobby erreichbar“ | keine Lobby `ONLINE` oder Task ohne `lobby: true` |
| Login: „Das Netzwerk startet gerade“ | CrimxProxy ist noch nicht mit dem Hub verbunden (Hub-Port belegt? `logs/controller.log`, `screen Proxy-1`) |
| Spieler fliegen beim Wechsel auf Paper-Server | Forwarding passt nicht: `velocity.toml` nicht gepatcht (Proxy einmal neu starten) oder `paper-global.yml` im Template überschreibt die vom Controller |
| Keine Spielserver starten | Task-Name in `CrimxLobby/config.yml` stimmt nicht, Task im Wartungsmodus oder `max-services` erreicht |
| Spielserver bleibt „startet“ im Menü | MlgWars, BedWars und Keksturm finden keine vollständige Map des Modus. FIB generiert noch. Log prüfen |
| Bingo-Runde startet nicht | Welt wird noch generiert oder wartet auf eine andere Runde (Scoreboard). Bei vielen Wartenden nicht `matches.max` erhöhen, sondern mehr Server zulassen |
| Wartelobby-Position nach Neustart weg | `spawns.yml` nicht mit `copy` ins Template übernommen |
| Void-Welt generiert plötzlich Landschaft | Welt ohne CrimxUtils geladen: CrimxUtils fehlt im Template oder die Welt steht nicht in `worlds.yml` |
| Ränge unterschiedlich | LuckPerms nutzt nicht überall dieselbe Datenbank |
| „Die Map wird noch geladen“ beim Join | normal direkt nach dem Start einer Runde |
| BedWars/Keksturm/MlgWars: „Die Runde konnte nicht geladen werden“ | keine vollständige Map des Modus oder die Wartelobby fehlt. Log prüfen |
| Spieler stehen nach Rundenende kurz unsichtbar am Spawn der Hauptwelt | normal: Warteraum bis zur Lobby-Weiterleitung; nach 15 s ohne Lobby werden sie gekickt |
| Panel nicht erreichbar | lauscht nur auf `127.0.0.1`: SSH-Tunnel oder Reverse Proxy (13) |

---

## 15. Von CloudNet umziehen

1. CloudNet stoppen.
2. Den Inhalt von `local/templates/<Task>/default` nach `templates/<task>/default` kopieren (kleingeschrieben wie
   in den Tasks), die gemeinsamen Plugins nach `templates/global/paper`.
3. Aus allen Templates entfernen: die CloudNet-Bridge-Jar samt Ordner, `server.properties`, `config/paper-global.yml`,
   `eula.txt` und die CloudNet-Wrapper-Dateien.
4. `plugins/CrimxAPI/config.yml`: `network.bridge` ist entfallen, `lobby-tasks` darf leer sein.
5. MongoDB, Maps, Stats und LuckPerms bleiben unverändert.
