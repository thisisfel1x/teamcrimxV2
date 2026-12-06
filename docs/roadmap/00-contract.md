# 00 · Vertrag

Der Vertrag ist das, worauf sich alle anderen Pakete verlassen: Records, Interfaces und Collections.
Ihn setzt **nur der Koordinator** um (Welle 0), als kompilierende Interfaces mit Javadoc, aber ohne Logik.
Danach ändert ihn niemand außer dem Koordinator. Braucht ein Paket etwas Neues, schreibt es das unter
„Wünsche an den Vertrag“ in seinen Abschlussbericht.

Die Signaturen unten sind der Entwurf. Beim Umsetzen dürfen Namen noch angepasst werden; danach gilt der Code.

## CrimxAPI (ohne Paper)

### `network.MatchState`

```java
public enum MatchState {
    LOADING,   // worlds are being loaded, nobody can join yet
    WAITING,   // waiting lobby, players can join
    RUNNING,   // round running, only spectators can join (and rejoining players)
    ENDING     // results and ending countdown, nobody can join
}
```

### `network.MatchInfo`

Wie ein `ServerInfo`, aber für ein Match. Die Lobby zeigt nur noch `MatchInfo`s an.

```java
public record MatchInfo(
        String id,               // network-wide unique and shown to players, e.g. "BedWars-12"
        String server,           // the real server the match runs on
        String task,             // task of that server, e.g. "BedWars"
        String variant,          // QuickJoin variant id, e.g. "bedwars-8x1"
        @Nullable String map,
        MatchState state,
        Set<UUID> players,       // playing (also players who left and may rejoin are NOT in here)
        Set<UUID> spectators,
        int maxPlayers,
        String motd,
        Map<String, Object> properties) {

    public boolean isJoinable() { return this.state == MatchState.WAITING && this.players.size() < this.maxPlayers; }
    public int freeSlots() { return this.maxPlayers - this.players.size(); }
}
```

Server, die keine Matches veröffentlichen (ForceItemBattle, Setup-Server), erscheinen in `getMatches()` als
**ein** Match mit `id = server` (die Bridge baut es aus dem `ServerInfo`). So braucht die Lobby nur einen Weg.

### `NetworkBridge` (Erweiterung)

```java
/** Publishes the matches of this server; replaces the previous list. Call it when something changed, at most every second. */
void publishMatches(List<MatchInfo> matches);

/** @return every match of the network, also one per server without matches */
List<MatchInfo> getMatches();

/** @return the match the player plays or watches, {@code null} if none (lobby, offline) */
default @Nullable MatchInfo getMatchOf(UUID uniqueId) { /* scan getMatches() */ }

/** @return free match slots this server can still create (published with the server state) */
// stored as server property "match-capacity", read via ServerInfo#intProperty
```

`CloudNetBridge`: Matches als JSON in einer Service-Property `matches`, Kapazität als `match-capacity`.
Die neue Cloud-Bridge (Paket 03) macht dasselbe über den Controller.

### `match.MatchRole`, `match.MatchAssignment`, `match.MatchAssignmentService`

Wer einen Spieler auf ein Match schickt, schreibt vorher eine Zuweisung. Der Spielserver liest sie beim Login.

```java
public enum MatchRole { PLAY, SPECTATE }

public record MatchAssignment(UUID uniqueId, String server, String matchId, MatchRole role, long expiresAt) {}

public final class MatchAssignmentService {     // collection match_assignments, _id = player UUID
    void assign(UUID uniqueId, String server, String matchId, MatchRole role);  // replace, expires after 30 s
    @Nullable MatchAssignment take(UUID uniqueId, String server);  // findOneAndDelete, only unexpired and for this server
    void clear(UUID uniqueId);
}
```

### `match.MatchRouter`

Der einzige Weg, einen Spieler (oder eine Party) in ein Match zu schicken. Lobby, Freunde, JoinMe und Party nutzen nur diese Klasse.

```java
public final class MatchRouter {
    /** Assignment + connect. If the player already is on that server, the server picks up the assignment itself. */
    void send(UUID uniqueId, MatchInfo match, MatchRole role);
    /** The leader and the online party members, all with the same match */
    void sendParty(UUID leader, Collection<UUID> members, MatchInfo match, MatchRole role);
}
```

Liegt der Spieler schon auf dem Zielserver (Match-Wechsel ohne Serverwechsel), schickt der Router eine
Netzwerk-Nachricht statt `connect`; der Server holt dann die Zuweisung ab. Dafür bekommt die `NetworkBridge`:

```java
void sendServerMessage(String server, String channel, Map<String, Object> payload);
void addServerMessageListener(String channel, Consumer<Map<String, Object>> listener);
```

### `match.MatchIds`

```java
public final class MatchIds {   // collection counters, _id = task, field n
    /** @return e.g. "BedWars-12"; numbers grow per task and wrap at 999 */
    String next(String task);
}
```

### Neue Collections

| Collection | Inhalt |
|---|---|
| `match_assignments` | `_id` = UUID, `server`, `matchId`, `role`, `expiresAt` (TTL-Index) |
| `counters` | `_id` = Task, `n` |

`CrimxAPI` bekommt Accessors `assignments()`, `matchRouter()`, `matchIds()`.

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

public record MatchSpec(String variant, @Nullable String map, Map<String, Object> properties) {}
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
