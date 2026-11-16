# teamcrimxV2

Minecraft-Minigames-Netzwerk für Paper 26.3 (Java 25) auf CloudNet v3.

| Modul | Inhalt |
|---|---|
| `CrimxAPI` | Plattformunabhängig: MongoDB-Zugriff, Coins, Freunde, Party, Clans, Cosmetic-Daten. Keine Paper-Abhängigkeit. |
| `CrimxPaper` | Das Plugin `CrimxAPI` für alle Paper-Server: Commands, Cosmetics, NPCs, Scoreboards, Utilities. Enthält `CrimxAPI` und alle geteilten Bibliotheken. |
| `CrimxLobby` | Lobby: Navigator, Profil, Cosmetics, Coinshop, MlgWars-QuickJoin. |
| `MlgWars` | Das MlgWars-Minispiel. |

`Bingo`, `CaptureTheFlag` und `FloorIsLava2` enthalten noch den alten 1.19-Stand und sind nicht Teil des Builds.

## Bauen

```
./gradlew build
```

Die Plugins liegen danach in `CrimxPaper/build/libs/CrimxAPI-*.jar`, `CrimxLobby/build/libs` und `MlgWars/build/libs`.

## Server

- Jeder Server braucht `CrimxAPI-*.jar` und die CloudNet-Bridge. MlgWars zusätzlich LibsDisguises und FastAsyncWorldEdit.
- Die Datenbank wird in `plugins/CrimxAPI/config.yml` eingestellt (`mongodb.uri`, `mongodb.database`).

## Tests

`CrimxAPI` enthält Integrationstests für Coins, Freunde und Party. Sie laufen nur, wenn eine MongoDB angegeben ist:

```
CRIMX_TEST_MONGO_URI=mongodb://localhost:27017 ./gradlew :CrimxAPI:test
```
