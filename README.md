# teamcrimxV2

Aufbau, Code-Stil und Nachrichtenformat stehen in [CLAUDE.md](CLAUDE.md), die Einrichtung von CloudNet und allen Plugins Schritt für Schritt in [SETUP.md](SETUP.md).

Minecraft-Minigames-Netzwerk für Paper 26.3 (Java 25) auf CloudNet v4 (4.0.0-RC17).

| Modul | Inhalt |
|---|---|
| `CrimxAPI` | Plattformunabhängig: MongoDB-Zugriff, Coins, Freunde, Party, Clans, Cosmetic-Daten. Keine Paper-Abhängigkeit. |
| `CrimxPaper` | Das Plugin `CrimxAPI` für alle Paper-Server: Commands, Cosmetics, NPCs, Scoreboards, Utilities. Enthält `CrimxAPI` und alle geteilten Bibliotheken. |
| `CrimxLobby` | Lobby: Navigator, Profil, Cosmetics, Coinshop, QuickJoin der Spiele. |
| `MlgWars` | Das MlgWars-Minispiel. |
| `Bingo` | Das Bingo-Minispiel. |
| `BedWars` | Klassisches BedWars (Bronze, Eisen, Gold) auf AdvancedSlimePaper, Maps als Slime-Welten in MongoDB. |
| `ForceItemBattle` | Teams suchen zufällige Items gegen die Zeit, Auflösung am Ende Team für Team. Übernommen aus dem eigenständigen Repo `thisisfel1x/forceitem-battle` (Stand 1.2.0). |
| `CrimxUtils` | Admin-Werkzeuge für jeden Server: Welten erstellen, laden, entladen und dorthin teleportieren (`/world`). |
| `Keksturm` | Team-Strategiespiel auf AdvancedSlimePaper: Cookies sammeln, Maschinen und Upgrades kaufen, den eigenen Turm als Erstes füllen. Maps als Slime-Welten in MongoDB. |

`CaptureTheFlag` und `FloorIsLava2` enthalten noch den alten 1.19-Stand und sind nicht Teil des Builds.

## Bauen

```
./gradlew build
```

Die Plugins liegen danach in `CrimxPaper/build/libs/CrimxAPI-*.jar`, `CrimxLobby/build/libs`, `MlgWars/build/libs`, `Bingo/build/libs`, `BedWars/build/libs`, `ForceItemBattle/build/libs`, `Keksturm/build/libs` und `CrimxUtils/build/libs`.

## Server

- Jeder Server braucht `CrimxAPI-*.jar`, die CloudNet-Bridge und LuckPerms (Ränge, Prefixe, Permissions). MlgWars zusätzlich LibsDisguises und FastAsyncWorldEdit.
- Die Datenbank wird in `plugins/CrimxAPI/config.yml` eingestellt (`mongodb.uri`, `mongodb.database`).

## Tests

`CrimxAPI` enthält Integrationstests für Coins, Freunde und Party. Sie laufen nur, wenn eine MongoDB angegeben ist:

```
CRIMX_TEST_MONGO_URI=mongodb://localhost:27017 ./gradlew :CrimxAPI:test
```
