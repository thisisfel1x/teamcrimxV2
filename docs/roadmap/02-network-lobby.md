# 02 · Netzwerk und Lobby

**Ziel:** Alles, was Spieler auf einen Spielserver schickt, schickt sie stattdessen in ein Match.

**Branch:** `ws/network-lobby` · **Hängt ab von:** 00 · **Kann parallel zu:** 01, 03

## Gehört dir

- `CrimxLobby/**`
- `CrimxPaper/.../command/` (`/friend`, `/party`, `/joinme`) und `CrimxPaper/.../listener/` (Party nachziehen)
- `CrimxAPI/.../network/CloudNetBridge.java` (nur die neuen Vertragsmethoden)
- `CrimxAPI/.../match/**` (Umsetzung der Vertragsklassen, nicht ihre Form)

## Nicht anfassen

`crimxpaper.game.**` (Paket 01), Spielmodule, Cloud-Module.

## Aufgaben

1. **Vertragsklassen umsetzen:** `MatchAssignmentService` (TTL-Index auf `expiresAt`), `MatchIds` (`$inc` mit Upsert), `MatchRouter`.
2. **`CloudNetBridge`:** `publishMatches` (Service-Property `matches` als JSON-Liste), `getMatches` (alle Services lesen, Server ohne Matches als ein Match), `sendServerMessage`/`addServerMessageListener` über CloudNet-Channel-Messages.
3. **QuickJoin (`QuickJoinService`)**
   - Freie Plätze = joinbare Matches (vollstes zuerst), Spieler per `MatchRouter` zuweisen.
   - Gibt es kein passendes Match: Server mit `match-capacity > 0` bekommt eine Anfrage „Match für Variante X anlegen“ (Server-Nachricht `match-create`, abgesichert mit `tryClaim`). Erst wenn kein Server Kapazität hat, startet die Queue einen neuen Server (wie heute).
   - Startkapazität zählt auch Matches im Zustand `LOADING`.
4. **`GameMenu`/`ServerMenu`:** zeigen Matches (Name = Match-ID, Map, Spieler/Max, Status). Beitreten und Zuschauen über `MatchRouter`.
5. **Freunde:** Anzeige „ist auf BedWars-12“ über `getMatchOf`, sonst Servername. `/friend jump` → `MatchRouter` (Zuschauer, wenn das Match läuft).
6. **JoinMe:** zeigt und verbindet auf das Match des Absenders.
7. **Party:** Wechselt der Leader in ein Match, ziehen die Mitglieder per `sendParty` in dasselbe Match nach (nicht nur auf denselben Server).
8. **`/setupserver`** bleibt wie heute (Setup-Server veröffentlichen keine Matches).

## Fertig, wenn

- `./gradlew build` grün.
- Mit Servern ohne Matches (heutiger Stand) verhält sich alles wie bisher.
- `CLAUDE.md`: Abschnitte Matchmaking, Collections (`match_assignments`, `counters`) aktualisiert.

## Startprompt

```
Lies CLAUDE.md, docs/roadmap/README.md, docs/roadmap/00-contract.md und docs/roadmap/02-network-lobby.md.
Setze Paket 02 um. Halte dich an „Gehört dir“ und „Nicht anfassen“. Committe nach jedem Schritt.
Am Ende: kurzer Bericht mit Stand, offenen Punkten und Wünschen an den Vertrag.
```
