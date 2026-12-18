# 03 · Eigenes Cloud-System (CrimxCloud)

**Ziel:** CloudNet wird überflüssig. Ein Controller startet alle Server aus Templates als lokale Prozesse, ein
Velocity-Plugin verwaltet die Spieler, und eine zweite `NetworkBridge` spricht mit beiden. Die Spiel- und
Lobby-Plugins merken davon nichts.

**Branch:** `feat/crimx-cloud` (abgezweigt von `feat/new-cloud-system` bei `18dafe6`, 08.12.2026)

## Entscheidungen (Felix, 08.12.2026)

| # | Thema | Entscheidung |
|---|---|---|
| C1 | Sprache | Java 25, Gradle wie der Rest |
| C2 | Root | **kein Multi-Root**: ein Rechner, alle Prozesse lokal, kein Node-zu-Node |
| C3 | Tabliste | **Header/Footer netzwerkweit** (Netzwerkname, Spieler gesamt, Server, Ping). Die Spielerliste bleibt pro Server, Team-Tablisten der Spiele bleiben unberührt |
| C4 | Server-Jars | Paper und Velocity per **Auto-Download** über die PaperMC-API (feste Version, SHA-256 geprüft, Update per Befehl). AdvancedSlimePaper legt der Admin selbst nach `software/` |
| C5 | Proxys | **einer**, das Protokoll erlaubt mehrere (Spielerzahl, Senden, Wartung über alle) |
| C6 | Bedienung | Konsole, Ingame-Befehle am Proxy **und Web-Panel** |
| C7 | Abhängigkeiten | nur aktuelle, gepflegte Versionen; Versionen beim Einbau von Maven Central, alle im Version-Catalog |

## Module

| Modul | Inhalt |
|---|---|
| `CrimxCloudProtocol` | Nachrichten als Records, JSON-Codec (Gson). Keine weiteren Abhängigkeiten. Wird in CrimxPaper, CrimxProxy und CrimxCloud eingebunden |
| `CrimxCloud` | Controller, eigenständige Anwendung (Shadow-Jar, `java -jar CrimxCloud.jar`) |
| `CrimxProxy` | Velocity-Plugin |
| `CrimxAPI/.../network/cloud` | `CrimxCloudBridge implements NetworkBridge` (WebSocket-Client des JDK) |

`PaperNetworkBridge` ist ein Dekorator um die `CrimxCloudBridge`. Die `CloudNetBridge` und die Auswahl
`network.bridge` sind seit dem Umstieg entfernt (Felix: „Umbau der Plugins auf die neue API“, 08.12.2026); ein
Server, der nicht vom Controller gestartet wurde, schaltet das CrimxAPI-Plugin ab.

## Architektur

```
            ┌──────────────────── CrimxCloud (Controller) ────────────────────┐
            │ Tasks (YAML) · Templates · Software · Prozesse · Ports           │
            │ Registry: Server, Spieler → Proxy/Server, Zustände, Properties    │
            │ Hub (WebSocket, 127.0.0.1)   ·   Panel + REST (HTTP, 127.0.0.1)   │
            │ Konsole (JLine)                                                   │
            └──────▲──────────────────▲──────────────────▲───────────▲──────────┘
                   │ WS + Token       │                  │           │ HTTPS über Reverse Proxy
            CrimxProxy (Velocity)  CrimxCloudBridge  CrimxCloudBridge   Browser
                                   (Lobby)           (Spielserver)
```

- **Prozesse ohne Docker:** `ProcessBuilder`, Arbeitsordner `running/<Server>/`, Log nach `logs/<Server>.log`
  (rotierend). Dynamische Server werden nach dem Stoppen gelöscht, statische liegen unter `static/<Server>/`.
- **Ein Server entsteht aus:** Software-Jar, Templates in Reihenfolge (`global/paper`, `global/all`,
  `<task>/default`), erzeugte `server.properties` (Port, `online-mode=false`) und `config/paper-global.yml`
  (Velocity-Forwarding mit Secret), Umgebungsvariablen `CRIMX_CLOUD_HUB` und `CRIMX_CLOUD_TOKEN`, die Datei
  `crimx-cloud.json` (Name, Task, Gruppen, Lobby, Start-Properties), damit die Plugins schon beim Laden wissen,
  wer sie sind.
- **Zustand:** Nur der Controller hält ihn im Speicher. Stürzt er ab, beendet er beim nächsten Start die übrig
  gebliebenen Prozesse (PID-Datei im Serverordner) und startet `min-services` neu; ohne Prozess-Handle und Konsole
  ließen sie sich nicht mehr verwalten. Bricht nur die Hub-Verbindung ab, melden sich Server und Proxy mit ihrem
  Stand neu an (Hello mit Spielern, Zustand, Properties).
- **Spielernamen/UUIDs** für Offline-Spieler aus der `users`-Collection (MongoDB), keine eigene Datenhaltung.

## Sicherheit

- Hub und Panel lauschen nur auf `127.0.0.1` (eigene Ports). Fremde Rechner erreichen sie nicht.
- Hub: Token pro Start zufällig erzeugt (oder aus der Config), per Umgebungsvariable an die Prozesse,
  zeitkonstant geprüft; jede Verbindung meldet ihren Servernamen, der Controller prüft, dass er ihn gestartet hat.
  Maximale Nachrichtengröße, unbekannte Nachrichten werden verworfen.
- Paper-Server: Velocity Modern Forwarding mit Secret, Ports nur auf `127.0.0.1` gebunden; nur der Proxy-Port ist
  öffentlich.
- Panel:
  - Konten aus der Konsole (`user create|delete|password|2fa`), Passwörter als **Argon2id**, optional **TOTP**.
  - Session-Cookie `HttpOnly`, `Secure`, `SameSite=Strict`, CSRF-Token für alle ändernden Anfragen,
    Sperre nach Fehlversuchen, Content-Security-Policy, keine Inline-Skripte.
  - Rollen: `admin` (alles) und `viewer` (nur lesen).
  - Zugriff von außen nur über einen Reverse Proxy mit HTTPS (z. B. Caddy) oder SSH-Tunnel; `docs/SETUP.md` beschreibt beides.
  - Oberfläche ohne npm-Build: HTML, CSS und JavaScript-Module im Jar, also keine npm-Lieferkette.
- Downloads (Paper, Velocity) nur über HTTPS von der PaperMC-API, SHA-256 gegen die API geprüft.

## Technik

| Zweck | Bibliothek |
|---|---|
| HTTP, WebSocket-Hub, REST, Panel-Dateien | Javalin 7 (Jetty 12) |
| WebSocket-Client in Paper und Velocity | `java.net.http.WebSocket` (JDK, keine Abhängigkeit) |
| JSON | Gson |
| Konsole | JLine 3 |
| YAML (Tasks, Config) | SnakeYAML Engine (YAML 1.2, sicheres Laden) |
| Logging | SLF4J 2 + Logback |
| Passwörter | Argon2id (Bouncy Castle) |
| Proxy | Velocity-API (aktuelle Version) |

## Funktionen

**Tasks** (`tasks/<name>.yml`, Befehle `task create|delete|list|info|set|template add/remove|group add/remove`)
- `software` (paper, velocity, asp), `memory`, `jvm-flags`, `templates`, `groups`, `min-services`,
  `max-services`, `static`, `maintenance`, `start-port`, `properties` (Standard-Start-Properties), `lobby`
  (Ziel für Login/Fallback).
- Gruppen (`groups/<name>.yml`) für gemeinsame Templates und Einstellungen.

**Server** (`start <task> [anzahl] [k=v …]`, `stop`, `restart`, `kill`, `list`, `info`, `screen`, `cmd`, `copy`)
- `min-services` werden gehalten, statische Server nach Absturz neu gestartet (mit Backoff).
- Sauberer Shutdown (`stop` an den Server, nach Timeout Kill), Controller-Stopp fährt erst Spielserver, dann
  Lobbys, dann den Proxy herunter.
- `info`: Zustand, Port, Spieler, MOTD, Properties, RAM, Laufzeit.
- `screen <server>`: Log live, Eingaben gehen an den Server; `copy <server> [template]` überträgt den Ordner
  ohne Logs und Caches zurück ins Template.

**Spieler** (`players`, `player <name>`, `send <spieler|server:x|task:x|all> <ziel>`, `kick`, `alert`)

**Software** (`software list|update <paper|velocity> [version]`)

**Proxy (CrimxProxy)**
- Server dynamisch registrieren/entfernen, Login auf die leerste Lobby (`lobby: true`), Fallback beim Kick.
- Header/Footer netzwerkweit (Config mit Platzhaltern), MOTD und Spielerzahl im Server-Ping, Wartungsmodus
  (global und pro Task) mit Bypass-Permission.
- Befehle: `/cloud …` (gleiche Befehle wie die Konsole, `crimxcloud.command`), `/find` (`crimxcloud.find`),
  `/alert` (`crimxcloud.alert`), `/maintenance` (`crimxcloud.maintenance`), `/hub` (`/lobby`, `/l`, ohne Recht).
  `/server`, `/glist` und `/send` sind die eingebauten Befehle von Velocity (`velocity.command.*`), sie arbeiten mit
  den registrierten Servern. Wartungs-Bypass: `crimxcloud.maintenance.bypass`. Rechte über LuckPerms auf Velocity.
- Führt `connect`, `sendMessage`, `broadcast`, `kick` des Controllers aus und meldet Join/Quit/Switch.

**Bridge (`CrimxCloudBridge`)**: alles aus `NetworkBridge` – Spieler, Nachrichten, Connect, Server-Liste,
Server starten, Start-Properties, Zustand veröffentlichen, Server-Nachrichten, Listener.

**Web-Panel**: Übersicht (Spieler, RAM, Server), Server (starten, stoppen, Log live, Befehl senden), Tasks
(anlegen, ändern), Spieler (suchen, senden, kicken), Wartung, Konten (nur Admin). REST-API derselben Funktionen
für das Panel; Live-Daten per WebSocket.

## Meilensteine

Jeder Meilenstein endet mit grünem `./gradlew build` und einem Commit. Stand 08.12.2026: 1 bis 6 fertig, CloudNet
ist entfernt. Offen ist Felix' Test auf echten Servern (`docs/SETUP.md` Abschnitt 14).

1. **Protokoll und Bridge** – `CrimxCloudProtocol`, `CrimxCloudBridge` mit Reconnect und lokalem Cache,
   Bridge-Auswahl in CrimxPaper, `PaperNetworkBridge` als Dekorator.
2. **Controller-Kern** – Config, Tasks, Gruppen, Templates, Software-Download, Ports, Prozesse,
   Konsole mit `task`, `start`, `stop`, `list`, `info`, `screen`, `cmd`, `copy`.
3. **Hub und Registry** – WebSocket-Hub, Anmeldung, Zustände, Server-Nachrichten, Spieler-Registry,
   `players`, `send`, `kick`, `alert`, Start aus der Lobby.
4. **CrimxProxy** – Velocity-Plugin mit Registrierung, Login/Fallback, Tab, MOTD, Wartung, Befehle.
5. **Web-Panel** – Konten, Login, 2FA, REST, Oberfläche, Live-Log.
6. **Umstieg** – CloudNet entfernt (`CloudNetBridge`, Abhängigkeiten, `depend: CloudNet-Bridge`), `docs/SETUP.md`
   komplett auf CrimxCloud umgeschrieben, Standard-Tasks im Jar (erster Start legt sie an).
   Optimierungen: `Ready`/`Stopping` (Zustand „startet“ bis zum ersten Tick, Selbst-Stopp kein Absturz),
   `max-parallel-starts`, `start-timeout-seconds`, gebündelte `ServerUpdate`s (100 ms), Velocity-Neustart nach
   dem ersten Start, Compact Object Headers, gepuffertes Server-Log.

## Fertig, wenn

- `./gradlew build` grün, Jars in `CrimxCloud/build/libs` und `CrimxProxy/build/libs`.
- Alle Plugins laufen unter CrimxCloud wie vorher unter CloudNet.
- `docs/SETUP.md` beschreibt das Aufsetzen ohne CloudNet Schritt für Schritt.
