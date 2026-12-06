# 03 · Eigenes Cloud-System

**Ziel:** CloudNet wird überflüssig. Ein kleiner Controller startet Server aus Templates, ein Velocity-Plugin
verwaltet Spieler, und eine zweite `NetworkBridge` spricht mit beiden. Die Plugins merken davon nichts.

**Branch:** `ws/cloud` · **Hängt ab von:** 00 · **Kann parallel zu:** allem

Weil das Paket sehr groß ist, ist es in Meilensteine geschnitten. **Eine Session pro Meilenstein**, jeweils mit Commit und Bericht.

## Gehört dir

- neu: `CrimxCloud/` (Controller, eigenständige Java-25-Anwendung, Shadow-Jar)
- neu: `CrimxProxy/` (Velocity-Plugin)
- neu: `CrimxAPI/.../network/cloud/**` (`CrimxCloudBridge` und Protokoll-Records)
- `settings.gradle.kts`, `gradle/libs.versions.toml` (nur neue Einträge)

## Nicht anfassen

`CloudNetBridge` (Paket 02), alle Spiel- und Lobby-Plugins. Wenn ein Plugin etwas braucht, das die Bridge nicht liefert: Wunsch an den Vertrag.

## Architektur (Entscheidungen D6–D8)

```
               ┌────────────── CrimxCloud (Controller) ──────────────┐
               │ Tasks (YAML) · Templates · Prozesse · Ports          │
               │ Registry: Server, Matches, Spieler → Server          │
               │ WebSocket-Hub · Konsole (list/start/stop/screen/...) │
               └───────▲───────────────────▲──────────────────▲──────┘
                       │ WebSocket (JSON)  │                  │
               CrimxProxy (Velocity)   CrimxCloudBridge   CrimxCloudBridge
               Spieler, connect,       in CrimxPaper      in CrimxPaper
               Fallback, Nachrichten   (Lobby)            (Spielserver)
```

- Prozesse ohne Docker: `ProcessBuilder`, Arbeitsordner `running/<Server>/`, Logs nach `logs/<Server>.log`.
- Ein Server wird gebaut aus: Server-Jar (Paper oder AdvancedSlimePaper), Templates in Reihenfolge (z. B. `global/paper` + `bedwars/default`), erzeugte `server.properties`/`paper-global.yml` (Port, Velocity-Secret), Start-Properties als `cloud.json` im Ordner.
- Dynamische Server werden nach dem Stoppen gelöscht (heute schon so, MongoDB hält alles Wichtige).
- Der Controller ist der einzige, der Zustand im Speicher hält. Fällt er aus, laufen Server weiter; sie verbinden sich neu und melden ihren Zustand wieder.
- Authentifizierung: gemeinsamer Token aus der Controller-Config, per Umgebungsvariable an die Prozesse.

## Meilensteine

1. **Protokoll und Bridge-Gerüst**
   Records für alle Nachrichten (Hello, ServerState, Matches, PlayerJoin/Quit/Switch, Connect, Message, StartServer, ...), JSON per Gson. `CrimxCloudBridge implements NetworkBridge` mit WebSocket-Client (JDK `java.net.http.WebSocket`), Reconnect, lokaler Cache der Registry. Auswahl der Bridge in `plugins/CrimxAPI/config.yml`: `network.bridge: cloudnet | crimx`.
2. **Controller: Tasks, Templates, Prozesse**
   Task-YAML (`name`, `software`, `templates`, `memory`, `min-services`, `max-services`, `static`, `port-range`, `groups`), Template-Kopie, Port-Vergabe, Start/Stop/Crash-Erkennung, `min-services` halten, Konsole mit `list`, `start <task> [k=v]`, `stop <server>`, `screen <server>` (Log folgen, Befehle senden), `copy <server> [template]`, `maintenance on|off`.
3. **Controller: WebSocket-Hub und Registry**
   Server/Proxy melden sich an, Zustände und Matches werden an alle verteilt, Server-Nachrichten weitergeleitet, `startServer`/`startPreparedServer` aus der Lobby.
4. **CrimxProxy (Velocity)**
   Server dynamisch registrieren/entfernen, Login auf eine Lobby (`lobby-tasks`), Fallback beim Kick, Spieler-Events an den Controller, `connect`/`sendMessage`/`broadcast` ausführen, Wartungsmodus mit Permission, MOTD und Spielerzahl im Server-Ping. LuckPerms läuft wie heute auf Velocity.
5. **Feinschliff und Umstieg**
   `SETUP.md`-Abschnitt „Ohne CloudNet“, Beispiel-Tasks für alle Spiele, Shutdown-Reihenfolge, Logs aufräumen. Die `CloudNetBridge` bleibt bis Welle 4 im Code.

## Was CloudNet heute leistet und wer es übernimmt

| CloudNet | Neu |
|---|---|
| Tasks, Templates, `service copy` | Controller (Meilenstein 2) |
| Server starten/stoppen, `minServiceCount` | Controller |
| Bridge: Spieler online, Server des Spielers, connect, Fallback, Nachrichten | CrimxProxy + Controller |
| Service-Properties, MOTD, Zustand | Registry im Controller |
| Channel-Messages | Server-Nachrichten über den Hub |
| Wartungsmodus | CrimxProxy |
| Konsole | Controller-Konsole |

## Fertig, wenn

- `./gradlew build` grün, neue Jars in `CrimxCloud/build/libs` und `CrimxProxy/build/libs`.
- Mit `network.bridge: cloudnet` verhält sich alles wie heute.
- `SETUP.md` beschreibt das Aufsetzen ohne CloudNet Schritt für Schritt.

## Startprompt (pro Meilenstein die Nummer ändern)

```
Lies CLAUDE.md, docs/roadmap/README.md, docs/roadmap/00-contract.md und docs/roadmap/03-cloud.md.
Setze Meilenstein 1 von Paket 03 um. Halte dich an „Gehört dir“ und „Nicht anfassen“. Committe nach jedem Schritt.
Am Ende: kurzer Bericht mit Stand, offenen Punkten und Wünschen an den Vertrag.
```
