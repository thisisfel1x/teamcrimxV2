# Standard-Tasks für CrimxCloud

Diese Tasks und Gruppen stecken im Jar des Controllers. Beim ersten Start (wenn es weder `tasks/` noch `groups/`
gibt) schreibt er sie in seinen Ordner und legt alle Template-Ordner an, die sie benutzen. Die Namen entsprechen
den Standardwerten der Configs (`lobby-task`, `mlgwars.task`, …).

| Template | Inhalt |
|---|---|
| `global/velocity` | `plugins/CrimxProxy-*.jar`, LuckPerms (Velocity) |
| `proxy/default` | optional: `velocity.toml`, Configs weiterer Proxy-Plugins |
| `global/paper` | `plugins/CrimxAPI-*.jar` mit `plugins/CrimxAPI/config.yml`, `CrimxUtils-*.jar`, LuckPerms mit Config |
| `lobby/default` | `CrimxLobby-*.jar`, Lobby-Welt, `plugins/CrimxLobby/`, `plugins/CrimxUtils/worlds.yml` |
| `<spiel>/default` | Jar und Config des Spiels, Wartelobby-Welt, `spawns.yml` (MlgWars zusätzlich LibsDisguises und FAWE) |

Alles Weitere steht in `docs/SETUP.md`.
