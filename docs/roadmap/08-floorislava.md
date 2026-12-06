# 08 · FloorIsLava neu

**Ziel:** FloorIsLava als neues Modul `FloorIsLava/` auf `crimxpaper.game`, von Anfang an als Match-Spiel.
Der alte Code in `FloorIsLava2/` (1.19, nicht im Build) dient nur als Vorlage für die Regeln und wird am Ende gelöscht.

**Branch:** `ws/floorislava` · **Hängt ab von:** 01 gemergt **und** beantworteten Fragen unten (D10)

## Gehört dir

- neu: `FloorIsLava/**`
- `settings.gradle.kts` (Include), `Prefix.FLOOR_IS_LAVA` über den Koordinator

## Nicht anfassen

`CrimxPaper`, `CrimxAPI`, andere Spiele.

## Was der alte Code macht (gelesen beim Planen)

| Phase | Alt |
|---|---|
| Lobby | Wartelobby-Welt `Wartelobby`, Countdown, Größe fest `12x1` (nur in der MOTD) |
| PreGame | 15 s, Spieler im Spielbereich, Startausrüstung: Steinspitzhacke und -axt (Effizienz I, unzerstörbar), 8 gebratenes Hammelfleisch |
| Farming | 5 min. Alle 40–60 s ein Zufallsevent: Ender-Games-Tausch zweier Spieler, Inventar-Mischen, zufälliger Trank-Effekt. Ein Lootdrop nach 40–50 s (Truhe mit roter Markierung, 3 + n Items aus Stufen: Blöcke, Essen, TNT, Enderperle, Setzlinge, Spinnweben, Eisen, Wassereimer, Feuerzeug, Tränke …) |
| Rising | Lava steigt alle 5 s um einen Block im Bereich 50×50 um den Weltspawn. Anzeige „sicher“/„nicht sicher“ (mehr als 2 Blöcke über der Lava). Erreicht die Lava den höchsten Block: PvP an |
| Szenario | Amboss-Regen |
| Ende | Letzter Überlebender gewinnt, Stats (`floorislava`), Armorstand-Stats in der Wartelobby |
| Welt | **zufällig generierte Hauptwelt**, Weltgrenze 50 um den Spawn |

## Fragen an Felix (vor dem Start beantworten)

1. **Welt pro Match:** (a) zufällig generiert wie früher (nur ein 50×50-Bereich, also wenige Chunks, das geht schnell) oder (b) vorbereitete Maps als Slime-Welten wie bei BedWars?
2. **Größen/Varianten:** nur `12x1` oder mehrere (z. B. 8x1, 16x1, Teams 2er)?
3. **Zeiten:** Farming 5 min, Lava alle 5 s ein Block – beibehalten oder ändern (z. B. schneller werdend)?
4. **Events:** die drei alten plus Amboss-Regen behalten? Neue Ideen?
5. **Lootdrops:** wie viele pro Runde (alt: einer), gleiche Loot-Tabelle?
6. **PvP:** erst wenn die Lava oben ist (alt) oder schon früher?
7. **Ende:** Was passiert, wenn mehrere ganz oben überleben (Zeitlimit, Lava steigt weiter, Weltgrenze schrumpft)?
8. **Coins:** wie viele für Sieg, Kill, Teilnahme?
9. **Stats:** Spiele, Siege, Kills, Tode, überlebte Höhe?
10. **Kits/Shop:** keine (alt) oder etwas Neues?

## Aufgaben (nach den Antworten)

1. Modul anlegen wie BedWars (Gradle, `plugin.yml`, `config.yml` mit allen Zahlen, `softdepend: [CrimxUtils]`), Paper-Server: AdvancedSlimePaper.
2. `FilMatch extends GameMatch`, Timer `Lobby → PreGame → Farming → Rising → Ending` über `GameTimer`/`MatchTasks`.
3. Lava-Anstieg schonend: pro Tick nur einen Teil der Ebene setzen (50×50 = 2.500 Blöcke pro Schritt), ohne Physik-Updates.
4. Events und Lootdrops über eine Registry mit Konstruktor-Referenzen (keine Reflection wie im Altcode).
5. Stats über `StatsRepository`, Coins, `StatsCommand`, Wartelobby mit Top-3-NPCs (`WaitingLobby`), Chat über `GameChatListener`.
6. Lobby: QuickJoin-Varianten in `GameVariants`, NPC-Position `FLOOR_IS_LAVA` gibt es schon.
7. `FloorIsLava2/` löschen, `CLAUDE.md` und `SETUP.md` ergänzen.

## Fertig, wenn

- `./gradlew build` grün, Jar in `FloorIsLava/build/libs`, Doku ergänzt, Testliste im Bericht.

## Startprompt

```
Lies CLAUDE.md, docs/roadmap/README.md, docs/roadmap/00-contract.md und docs/roadmap/08-floorislava.md
(inkl. der Antworten auf die Fragen). Setze Paket 08 um. Halte dich an „Gehört dir“ und „Nicht anfassen“.
Committe nach jedem Schritt. Am Ende: kurzer Bericht mit Stand, Testliste und offenen Punkten.
```
