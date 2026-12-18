# teamcrimxV2

Minecraft-Minigames-Netzwerk für Paper 26.3 (Java 25) auf dem eigenen Cloud-System CrimxCloud.

| Dokument | Inhalt |
|---|---|
| [CLAUDE.md](CLAUDE.md) | Aufbau, Code-Stil, Nachrichtenformat |
| [docs/SETUP.md](docs/SETUP.md) | Referenz: Controller, Tasks, Templates, Proxy, LuckPerms, jedes Plugin, Permissions, Tests |
| [docs/ERSTE-EINRICHTUNG.md](docs/ERSTE-EINRICHTUNG.md) | Erster Start Schritt für Schritt (Ränge, Lobby, erste Testrunden) |
| [docs/roadmap/](docs/roadmap/README.md) | Plan des Umbaus (Match-System, Cloud) |
| [docs/keksturm/cookies-masterplan.md](docs/keksturm/cookies-masterplan.md) | Recherche und Plan zu Keksturm |
| [scripts/map-convert/](scripts/map-convert/README.md) | Alte Maps auf die aktuelle Version umwandeln |

| Modul | Inhalt |
|---|---|
| `CrimxCloudProtocol` | Protokoll des Cloud-Systems (Pakete, JSON, WebSocket-Client). |
| `CrimxCloud` | Controller des Cloud-Systems: Server starten, Templates, Konsole, Web-Panel. |
| `CrimxProxy` | Velocity-Plugin des Cloud-Systems: Lobby, Fallback, Tab, MOTD, Wartung, `/cloud`. |
| `CrimxAPI` | Plattformunabhängig: MongoDB-Zugriff, Coins, Freunde, Party, Clans, Cosmetic-Daten. Keine Paper-Abhängigkeit. |
| `CrimxPaper` | Das Plugin `CrimxAPI` für alle Paper-Server: Commands, Cosmetics, NPCs, Scoreboards, Utilities. Enthält `CrimxAPI` und alle geteilten Bibliotheken. |
| `CrimxLobby` | Lobby: Navigator, Profil, Cosmetics, Coinshop, QuickJoin der Spiele. |
| `MlgWars` | Das MlgWars-Minispiel. |
| `Bingo` | Das Bingo-Minispiel. |
| `BedWars` | Klassisches BedWars (Bronze, Eisen, Gold) auf AdvancedSlimePaper, Maps als Slime-Welten in MongoDB. |
| `ForceItemBattle` | Teams suchen zufällige Items gegen die Zeit, Auflösung am Ende Team für Team. Übernommen aus dem eigenständigen Repo `thisisfel1x/forceitem-battle` (Stand 1.2.0). |
| `CrimxUtils` | Admin-Werkzeuge für jeden Server: Welten erstellen, laden, entladen und dorthin teleportieren (`/world`). |
| `Keksturm` | Team-Strategiespiel auf AdvancedSlimePaper: Cookies sammeln, Maschinen und Upgrades kaufen, den eigenen Turm als Erstes füllen. Maps als Slime-Welten in MongoDB. |

`CaptureTheFlag` enthält noch den alten 1.19-Stand und ist nicht Teil des Builds.

## Bauen

```
./gradlew build
```

Die Plugins liegen danach in `CrimxPaper/build/libs/CrimxAPI-*.jar`, `CrimxLobby/build/libs`, `MlgWars/build/libs`, `Bingo/build/libs`, `BedWars/build/libs`, `ForceItemBattle/build/libs`, `Keksturm/build/libs` und `CrimxUtils/build/libs`.

## Server

- `./gradlew deployCloud` legt Controller, alle Plugins und LuckPerms nach `run/cloud`, danach `java -jar CrimxCloud.jar` in diesem Ordner. Paper, Velocity und AdvancedSlimePaper lädt der Controller selbst.
- MongoDB lokal über `compose.yaml` mit dem Login aus `.env` (Vorlage `.env.example`).
- Alles Weitere in [docs/SETUP.md](docs/SETUP.md).

## Tests

`CrimxAPI` enthält Integrationstests für Coins, Freunde und Party. Sie laufen nur, wenn eine MongoDB angegeben ist:

```
CRIMX_TEST_MONGO_URI=mongodb://localhost:27017 ./gradlew :CrimxAPI:test
```
