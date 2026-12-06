# 00 · Vertrag

Der Vertrag ist das, worauf sich alle anderen Pakete verlassen: Records, Interfaces und Collections.
Ihn setzt **nur der Koordinator** um (Welle 0), als kompilierende Interfaces mit Javadoc, aber ohne Logik.
Danach ändert ihn niemand außer dem Koordinator. Braucht ein Paket etwas Neues, schreibt es das unter
„Wünsche an den Vertrag“ in seinen Abschlussbericht.

Die Signaturen unten sind der Entwurf. Beim Umsetzen dürfen Namen noch angepasst werden; danach gilt der Code.

## CrimxAPI (ohne Paper) – umgesetzt

Alles im Package `crimxapi.match`, Accessors an `CrimxAPI`: `matches()`, `assignments()`, `matchIds()`, `matchRouter()`.

| Klasse | Aufgabe |
|---|---|
| `MatchState` | `LOADING`, `WAITING`, `RUNNING`, `ENDING`; `isJoinable()` für LOADING/WAITING |
| `MatchRole` | `PLAY`, `SPECTATE` |
| `MatchInfo` | Ein Match, wie das Netzwerk es sieht (`id` = Name für Spieler, `server`, `task`, `variant`, `map`, `state`, `players`, `spectators`, `maxPlayers`, `motd`, `properties`). `ofServer(ServerInfo)` macht aus einem Server ohne Matches ein Match mit `id = server` |
| `MatchService` | Registry in MongoDB (`matches`): `publish(server, matches)` ersetzt die Matches eines Servers, `removeAll(server)`, `all()`, `ofTask`, `byId`, `byPlayer`. Server veröffentlichen spätestens alle `HEARTBEAT_MILLIS` (10 s); ältere Einträge als `STALE_MILLIS` (30 s) gelten als weg |
| `MatchAssignment` + `MatchAssignmentService` | Zuweisung vor dem Verbinden (`match_assignments`, 30 s gültig): `assign(uuid, server, matchId, role, variant, properties)`, `take(uuid, server)` (nur einer bekommt sie), `clear` |
| `MatchIds` | `next(task)` → `BedWars-12` (Zähler in `counters`) |
| `MatchRouter` | Einziger Weg in ein Match: `send(uuid(s), match, role)` und `sendTo(players, server, matchId, role, variant, properties)` für Matches, die der Server erst anlegt. Liegt der Spieler schon auf dem Server, geht statt `connect` eine Server-Nachricht `crimx:match-assign` raus |
| `PartyService#followLeaderIntoMatch` | Party zieht in das Match des Leaders nach |

**Warum MongoDB statt Cloud-Properties:** Die Registry funktioniert so mit jeder `NetworkBridge` gleich; die neue Cloud muss für Matches nichts umsetzen.

`NetworkBridge` bekommt nur Server-Nachrichten dazu (CloudNet: Channel-Messages):

```java
void sendServerMessage(String serverName, String channel, Map<String, String> payload);
void addServerMessageListener(String channel, Consumer<Map<String, String>> listener);
```

Ein Server mit Matches meldet in `publishServerState` die Property `match-capacity` (freie Match-Plätze) und
`matches: true`; `joinable` ist dann `true`, solange er Kapazität hat oder ein Match offen ist.

### Neue Collections

| Collection | Inhalt |
|---|---|
| `matches` | `_id` = Match-ID, `server`, `task`, `variant`, `map`, `state`, `players`, `spectators`, `maxPlayers`, `motd`, `properties`, `updatedAt` (TTL 5 min) |
| `match_assignments` | `_id` = UUID, `server`, `matchId`, `role`, `variant`, `properties`, `expiresAt` (TTL) |
| `counters` | `_id` = `match:<Task>`, `n` |

### Ablauf: Spieler kommt auf einen Match-Server

1. Absender schreibt die Zuweisung (`MatchRouter`) und verbindet.
2. Server nimmt sie in `AsyncPlayerPreLoginEvent` (`take`).
3. Gibt es das Match noch nicht, legt der Server es aus `variant`/`properties` mit genau dieser ID an (Obergrenze ist hier weich, damit nie jemand abgewiesen wird).
4. Ohne Zuweisung: Rejoin in ein laufendes Match, sonst offenes Match, sonst neues Match der Standard-Variante, sonst zurück in die Lobby.

## CrimxPaper (`crimxpaper.game.match`)

Nur die öffentliche Form; die Umsetzung macht Paket 01.

```java
/** One round. Subclassed by every game (BedWarsMatch, KtMatch, ...). Main thread only. */
public abstract class GameMatch {
    public final String id();
    public final MatchState state();
    protected final void setState(MatchState state);        // publishes

    public final Set<Player> players();                     // online, playing
    public final Set<Player> spectators();
    public final Audience audience();                       // players + spectators of this match only
    public final void broadcast(Component message);         // = audience().sendMessage
    public final MatchTasks tasks();                        // tasks cancelled on close
    public final Set<World> worlds();                       // waiting lobby + map, unloaded on close

    /** Load worlds etc.; the match becomes WAITING when the future completes */
    protected abstract CompletableFuture<Void> load();
    protected abstract void onJoin(Player player, MatchRole role, boolean rejoin);
    protected abstract void onQuit(Player player);
    /** @return true if the player may come back into the running round (e.g. still has a bed / is alive) */
    protected boolean canRejoin(UUID uniqueId) { return false; }
    protected abstract void onClose();
    public abstract MatchInfo info();                       // what the network sees
}

/** All matches of this server. One per game plugin. */
public final class MatchManager<M extends GameMatch> {
    public MatchManager(Plugin plugin, MatchConfig config, MatchFactory<M> factory);

    public Collection<M> matches();
    public @Nullable M byId(String id);
    public @Nullable M byPlayer(Player player);
    public @Nullable M byWorld(World world);
    public @Nullable M byEntity(Entity entity);              // via its world

    public CompletableFuture<M> create(MatchSpec spec);      // refuses if full / draining / low TPS
    public @Nullable M findOpen(String variant, int size);   // fullest joinable match with enough room
    public void move(Player player, M target, MatchRole role);
    public void close(M match);                              // players to lobby, worlds unloaded

    public boolean isDraining();
    public void drain();                                     // no new matches, stop when the last one closed
    public int capacity();                                   // free match slots right now
}

public record MatchSpec(@Nullable String id, String variant, Map<String, Object> properties) {}
public record MatchConfig(int max, double minTps, int recycleAfter, int recycleHours, String lobbyTask) {}
@FunctionalInterface public interface MatchFactory<M extends GameMatch> { M create(MatchContext context, MatchSpec spec); }
```

### Bestehende Bausteine bekommen ein Audience statt global zu senden

| Klasse | Änderung |
|---|---|
| `EndingTimer` | Variante für Matches: am Ende `MatchManager#close` statt Shutdown |
| `GameTimer` | läuft über `MatchTasks`, nicht über den Bukkit-Scheduler direkt |
| `GameChatListener`/`GameChatRules` | Empfänger = Audience des Matches des Senders |
| `MapVote`, `Voting` | Meldungen an ein übergebenes `Audience` |
| `WaitingLobby` | pro Match: Kopie der Wartelobby-Slime-Welt, Positionen relativ zur Welt |
| `TeamTabList` | eine Instanz pro Match (geht schon) |
| `IdleShutdown` | Server-Ebene: keine Matches und keine Spieler für X Minuten |
| `PartyTeams` | arbeitet auf den Spielern des Matches |

Alle Änderungen bleiben **abwärtskompatibel**: Mit `Audience` = `Bukkit.getServer()` verhalten sie sich wie heute (für ForceItemBattle).
