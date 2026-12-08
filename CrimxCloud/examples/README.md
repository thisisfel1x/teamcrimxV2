# Beispiel-Tasks für CrimxCloud

`tasks/` und `groups/` in den Ordner des Controllers kopieren (vor dem ersten Start oder danach mit
Neustart). Die Namen entsprechen den Standardwerten der Configs (`lobby-tasks`, `mlgwars.task`, …).

Templates, die es danach geben muss (Ordner unter `templates/`):

| Template | Inhalt |
|---|---|
| `global/velocity` | `plugins/CrimxProxy-*.jar`, LuckPerms (Velocity) |
| `proxy/default` | `velocity.toml` (nach dem ersten Start kopieren), Configs der Proxy-Plugins |
| `global/paper` | `plugins/CrimxAPI-*.jar` mit `plugins/CrimxAPI/config.yml`, `CrimxUtils-*.jar`, LuckPerms mit Config |
| `lobby/default` | `CrimxLobby-*.jar`, Lobby-Welt, `plugins/CrimxLobby/`, `plugins/CrimxUtils/worlds.yml` |
| `<spiel>/default` | Jar und Config des Spiels, Wartelobby-Welt, `spawns.yml` (MlgWars zusätzlich LibsDisguises und FAWE) |

Alles Weitere steht in `SETUP.md`, Abschnitt „Ohne CloudNet“.
