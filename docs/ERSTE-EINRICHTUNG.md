# Erste Einrichtung nach der Migration (lokal, `run/cloud`)

Stand 11.12.2026. Diese Anleitung führt Schritt für Schritt durch die erste Einrichtung des lokalen Netzwerks nach der
Migration aus der alten CloudNet-Cloud. Die ausführliche Referenz bleibt [SETUP.md](SETUP.md).

**Was schon erledigt ist**

- Alte Welten auf 26.3 umgewandelt: Lobby, die Wartelobbys von MlgWars, Bingo und ForceItemBattle sowie 25 MlgWars-Maps.
- Die MlgWars-Maps liegen als Slime-Welten in MongoDB (`mlgwars_maps`, `mlgwars_worlds`).
- Die Wartelobbys von MlgWars und Bingo stecken in `mlgwars_lobby` bzw. `bingo_lobby`.
- Die Lobby-Welt und die FIB-Wartelobby liegen in den Templates, die `spawns.yml` wurden übernommen.
- `./gradlew deployCloud` ist gelaufen:
  - aktuelle Jars, darunter der Controller mit den Fixes für Start-Timeout und `copy`
  - LuckPerms für Paper und Velocity mit MongoDB-Config
  - LuckPerms auch im statischen Proxy `static/Proxy-1`

**Was noch fehlt:** Ränge anlegen, ein paar NPC-Positionen in der Lobby setzen, die Spiele einmal testen.
BedWars und Keksturm sind nicht dabei, weil es für sie noch keine Maps gibt.

---

## 0. Vorbereitung

1. MongoDB läuft:
   ```
   docker compose ps
   ```
   `crimx-mongodb` muss `healthy` sein. Falls nicht: `docker compose up -d`.
2. Den Mac **nicht zuklappen** und am besten ans Netzteil hängen. Im Ruhezustand frieren alle Server ein; daran sind
   die Starts beim letzten Mal gescheitert.
3. Speicher: Mit `-Xms = -Xmx` und `AlwaysPreTouch` belegt jeder Server seinen ganzen Speicher sofort. Belegt werden
   Proxy 0,5 GB, Lobby 2 GB, MlgWars 3 GB, Bingo 4 GB und ForceItemBattle 4 GB. Bei 16 GB RAM teste deshalb **immer nur
   ein Spiel gleichzeitig**. Leere Spielserver beenden sich nach `game-idle-minutes` selbst. Schneller geht es mit
   `stop <server>` in der Controller-Konsole.

## 1. Cloud starten

```
cd run/cloud
caffeinate -i java -jar CrimxCloud.jar
```

`caffeinate -i` verhindert den Ruhezustand bei offenem Deckel, solange der Controller läuft.

- Nach etwa 30 s zeigt `list` die Server `Proxy-1` und `Lobby-1` als `ONLINE`.
- Beim ersten Start lädt LuckPerms seine Bibliotheken herunter. Das dauert ein paar Sekunden länger, es braucht Internet.
- Fehler stehen in `run/cloud/logs/<server>.log`. Ich lese dort mit, sag einfach Bescheid.

## 2. Einloggen

Minecraft 26.3, Server `localhost`. Du landest in der Lobby. In der Controller-Konsole zeigt `players` dich an.

Ohne Rang hast du noch keine Rechte. Das kommt im nächsten Schritt.

## 3. Ränge (LuckPerms)

Alle Server und der Proxy speichern die Ränge in der MongoDB-Datenbank `luckperms`. Du legst sie also nur einmal an.

Die Anzeige ist immer Prefix, dunkelgrauer Punkt, Name in der Rangfarbe:

| Gruppe | Anzeige | Gewicht | Rechte |
|---|---|---|---|
| `admin` | <span style="color:#AA0000">Admin</span> ● <span style="color:#AA0000">Name</span> | 100 | alles (`*`) |
| `vip` | <span style="color:#FFAA00">VIP</span> ● <span style="color:#FFAA00">Name</span> | 50 | Auto-Nick, JoinMe ohne Wartezeit, VIP-Sichtbarkeit, Map-Voting, `/start` |
| `default` | <span style="color:#AAAAAA">Spieler</span> ● <span style="color:#AAAAAA">Name</span> | 1 | keine zusätzlichen |

1. Diese Zeilen in die **Controller-Konsole** einfügen. Einfügen mehrerer Zeilen auf einmal geht, sonst einzeln:
   ```
   cmd Lobby-1 lp creategroup admin
   cmd Lobby-1 lp creategroup vip
   cmd Lobby-1 lp group default setweight 1
   cmd Lobby-1 lp group vip setweight 50
   cmd Lobby-1 lp group admin setweight 100
   cmd Lobby-1 lp group default meta setprefix 1 "<gray>Spieler <dark_gray>● <gray>"
   cmd Lobby-1 lp group vip meta setprefix 50 "<gold>VIP <dark_gray>● <gold>"
   cmd Lobby-1 lp group admin meta setprefix 100 "<dark_red>Admin <dark_gray>● <dark_red>"
   cmd Lobby-1 lp group vip parent add default
   cmd Lobby-1 lp group admin parent add vip
   cmd Lobby-1 lp group admin permission set * true
   cmd Lobby-1 lp group vip permission set crimxapi.nick true
   cmd Lobby-1 lp group vip permission set crimxapi.joinme.bypass true
   cmd Lobby-1 lp group vip permission set crimxlobby.vip true
   cmd Lobby-1 lp group vip permission set bedwars.mapvote true
   cmd Lobby-1 lp group vip permission set keksturm.mapvote true
   cmd Lobby-1 lp group vip permission set mlgwars.mapvote true
   cmd Lobby-1 lp group vip permission set bedwars.start true
   cmd Lobby-1 lp group vip permission set bingo.start true
   cmd Lobby-1 lp group vip permission set forceitembattle.start true
   cmd Lobby-1 lp group vip permission set keksturm.start true
   cmd Lobby-1 lp group vip permission set mlgwars.start true
   ```
2. Dich selbst zum Admin machen. `<dein-name>` ist dein Minecraft-Name; du musst dafür online sein:
   ```
   cmd Lobby-1 lp user <dein-name> parent add admin
   ```
3. Prüfen:
   - Tab-Liste und Nametag zeigen `Admin ● <dein-name>` in Dunkelrot.
   - Der Chat zeigt `Admin ● <dein-name>: Hallo`.
   - `/cloud list` im Spiel funktioniert. Damit ist auch der Proxy über dieselbe Datenbank versorgt.
   - `cmd Lobby-1 lp group admin info` zeigt Gewicht und Prefix.
4. Falls der Punkt als `?` erscheint (Zeichensatz der Konsole): Setze die drei `meta setprefix`-Befehle im Spiel als
   `/lp …`, ohne `cmd Lobby-1`.

**Optional:** Die LuckPerms-Bibliotheken ins Template legen, damit sie nicht jeder neue Server erneut lädt. Im Shell,
während `Lobby-1` läuft:
```
cp -R running/Lobby-1/plugins/LuckPerms/libs templates/global/paper/plugins/LuckPerms/
```

## 4. Lobby einrichten

Die alten Positionen sind übernommen: Spawn, Selbsthilfezentrale, Coinshop, MlgWars-NPC sowie die Navigator-Ziele
MlgWars und Bingo. Es fehlen:

| Position | Wofür | Jetzt? |
|---|---|---|
| `BINGO_NPC` | Bingo-NPC (QuickJoin) | ja |
| `FORCE_ITEM_BATTLE_NPC` | ForceItemBattle-NPC | ja |
| `FORCE_ITEM_BATTLE` | Navigator-Ziel ForceItemBattle | ja |
| `BEDWARS_NPC`, `BEDWARS`, `KEKSTURM_NPC`, `KEKSTURM` | BedWars und Keksturm | später, wenn es Maps gibt |

1. `/setup` öffnet das Menü mit allen Positionen.
   - **Rechtsklick** teleportiert dich hin: Prüfe kurz Spawn, NPCs und Navigator-Ziele, ob sie in der umgewandelten
     Welt noch passen.
   - **Linksklick** setzt die Position auf deinen Standort, mit Blickrichtung.
   - **Shift-Rechtsklick** entfernt eine Position.
2. Die drei fehlenden Positionen setzen. NPCs erscheinen sofort.
3. `/setup markers` zeigt schwebende Beschriftungen aller Positionen, `/setup check` listet, was noch fehlt.
4. **Ins Template sichern.** Das ist wichtig: `running/Lobby-1` wird beim nächsten Start gelöscht. In der Controller-Konsole:
   ```
   copy Lobby-1
   ```
   Das kopiert Welt, `plugins/CrimxLobby/spawns.yml` und `plugins/CrimxUtils/worlds.yml` nach `templates/lobby/default`.
   Jars und Configs aus `global/paper` bleiben draußen.

## 5. MlgWars testen

1. Im Spiel den MlgWars-NPC anklicken. Das `GameMenu` zeigt die Varianten Solo und Team.
2. **Shift-Klick** auf eine Variante startet eine Testrunde. Die gibt es nur für Admins und sie startet schon mit einem
   Spieler. Der Controller startet `MlgWars-1` auf AdvancedSlimePaper, du wirst verbunden, sobald er läuft.
3. Mitlesen in der Controller-Konsole: `screen MlgWars-1`, zurück mit `leave`.
4. Prüfen:
   - Wartelobby sieht aus wie früher, Top-3-NPCs stehen.
   - Map-Voting (Hotbar Slot 3), Kit-Auswahl.
   - Nach dem Countdown: richtige Map, Spawns auf den Inseln, Kisten gefüllt.
   - Spectator-Position nach dem Tod.
5. `/hub` bringt dich zurück. Mit `/match list` auf dem Server siehst du die Runden.

Wenn eine Map falsch aussieht (Spawns daneben, Blöcke fehlen), notiere den Namen. Positionen korrigierst du auf einem
Setup-Server: `/setupserver mlgwars`, dann `/setup edit <map>`.

## 6. Bingo testen

1. Erst `stop MlgWars-1`, wegen des Speichers.
2. Bingo-NPC, Shift-Klick auf eine Größe.
3. Beim ersten Start lädt Bingo die Item-Texturen von Mojang. Danach wartest du in der Wartelobby, während die Welt
   vorgeneriert wird; das Scoreboard zeigt den Fortschritt. Der Countdown beginnt erst danach.
4. Prüfen: Karte als Map in der Hand, Items abhaken, Sieg.
5. **Optional:** Die Texturen ins Template legen, damit nicht jeder Start sie neu lädt. Im Shell, während `Bingo-1` läuft:
   ```
   cp -R running/Bingo-1/plugins/Bingo/textures templates/bingo/default/plugins/Bingo/
   ```

## 7. ForceItemBattle testen

1. Erst `stop Bingo-1`.
2. FIB-NPC, Shift-Klick. ForceItemBattle hat eine Runde pro Server; die Spielwelt wird bei jedem Start neu generiert,
   der erste Start dauert deshalb etwas.
3. Prüfen:
   - Wartelobby und Top-3 sind da, das Voting der Spielzeit funktioniert.
   - Das Resourcepack mit den Item-Icons wird angeboten.
   - Die Bossbar zeigt das Item.
   - Am Ende kommt der Showcase.

## 8. Beenden

```
shutdown
```

Der Controller stoppt erst die Spielserver, dann die Lobby, dann den Proxy. Alles unter `running/` ist danach weg. Was
bleiben soll, muss vorher per `copy` ins Template (Schritt 4).

---

## Wenn etwas schiefgeht

| Symptom | Wo schauen |
|---|---|
| Server bleibt `STARTING` | `logs/<server>.log`; nach `start-timeout-seconds` (300 s) wird er beendet |
| „LuckPerms not found“ im Log | Jar fehlt in `templates/global/paper/plugins`, `./gradlew deployCloud` erneut ausführen |
| Ränge auf dem Proxy fehlen | `static/Proxy-1/plugins/luckperms/config.yml` muss auf dieselbe Datenbank zeigen |
| Kein Spielserver startet beim Klick | `list`, Task-Name und Wartung (`task info MlgWars`), Speicher frei? |
| Map lädt nicht | `logs/MlgWars-1.log`, nach dem Map-Namen suchen |

Nach Code-Änderungen: Controller mit `shutdown` beenden, `./gradlew deployCloud` ausführen, neu starten.
