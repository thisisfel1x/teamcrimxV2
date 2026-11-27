# teamcrimxV2

Aufbau, Code-Stil und Nachrichtenformat stehen in [CLAUDE.md](CLAUDE.md).

Minecraft-Minigames-Netzwerk für Paper 26.3 (Java 25) auf CloudNet v4 (4.0.0-RC17).

| Modul | Inhalt |
|---|---|
| `CrimxAPI` | Plattformunabhängig: MongoDB-Zugriff, Coins, Freunde, Party, Clans, Cosmetic-Daten. Keine Paper-Abhängigkeit. |
| `CrimxPaper` | Das Plugin `CrimxAPI` für alle Paper-Server: Commands, Cosmetics, NPCs, Scoreboards, Utilities. Enthält `CrimxAPI` und alle geteilten Bibliotheken. |
| `CrimxLobby` | Lobby: Navigator, Profil, Cosmetics, Coinshop, MlgWars-QuickJoin. |
| `MlgWars` | Das MlgWars-Minispiel. |
| `Bingo` | Das Bingo-Minispiel. |
| `BedWars` | Klassisches BedWars (Bronze, Eisen, Gold) auf AdvancedSlimePaper, Maps als Slime-Welten in MongoDB. |

`ForceItemBattle` ist ein eigenständiges Plugin und als Git-Submodul eingebunden (Branch `version/1.1`). Es behält sein eigenes Gradle-Projekt und wird als Composite Build mitgebaut. Nach dem Klonen: `git submodule update --init`.

`CaptureTheFlag` und `FloorIsLava2` enthalten noch den alten 1.19-Stand und sind nicht Teil des Builds.

## Bauen

```
./gradlew build
```

Die Plugins liegen danach in `CrimxPaper/build/libs/CrimxAPI-*.jar`, `CrimxLobby/build/libs`, `MlgWars/build/libs`, `Bingo/build/libs` und `BedWars/build/libs`.

## Server

- Jeder Server braucht `CrimxAPI-*.jar`, die CloudNet-Bridge und LuckPerms (Ränge, Prefixe, Permissions). MlgWars zusätzlich LibsDisguises und FastAsyncWorldEdit.
- Die Datenbank wird in `plugins/CrimxAPI/config.yml` eingestellt (`mongodb.uri`, `mongodb.database`).

## Tests

`CrimxAPI` enthält Integrationstests für Coins, Freunde und Party. Sie laufen nur, wenn eine MongoDB angegeben ist:

```
CRIMX_TEST_MONGO_URI=mongodb://localhost:27017 ./gradlew :CrimxAPI:test
```
