package de.fel1x.teamcrimx.crimxapi.match;

import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One match of the network as players see it. A match looks like a server of its own: its
 * {@link #id()} (e.g. {@code BedWars-12}) is the name shown in menus, friend lists and JoinMe.
 * <p>
 * Game servers that do not run matches (ForceItemBattle, setup servers) appear as one match per
 * server, see {@link #ofServer(ServerInfo)}.
 *
 * @param id         network wide unique, shown to players
 * @param server     the real server the match runs on
 * @param task       task of that server
 * @param variant    quick join variant id (e.g. {@code bedwars-8x1}), empty if unknown
 * @param map        name of the map, {@code null} while not decided
 * @param players    online players taking part
 * @param spectators online spectators
 * @param motd       short description (map and size)
 * @param properties custom values of the game (mode, size, ...)
 */
public record MatchInfo(String id, String server, String task, String variant, @Nullable String map, MatchState state,
                        Set<UUID> players, Set<UUID> spectators, int maxPlayers, String motd,
                        Map<String, Object> properties) {

    public MatchInfo {
        players = Set.copyOf(players);
        spectators = Set.copyOf(spectators);
        properties = Map.copyOf(properties);
    }

    /** @return {@code true} if players can be sent to the match to play */
    public boolean isJoinable() {
        return this.state.isJoinable() && this.players.size() < this.maxPlayers;
    }

    public int freeSlots() {
        return Math.max(0, this.maxPlayers - this.players.size());
    }

    public boolean contains(UUID uniqueId) {
        return this.players.contains(uniqueId) || this.spectators.contains(uniqueId);
    }

    /** @return {@code true} if this is a whole server without matches ({@link #ofServer}) */
    public boolean isServer() {
        return this.id.equals(this.server);
    }

    /**
     * A server without matches as one match. Its players are not known, only their number - the
     * player set contains placeholder ids so that {@link #players()}.size() is right.
     */
    public static MatchInfo ofServer(ServerInfo server) {
        // an empty server that is not joinable is still loading its map or world
        MatchState state = !server.online() || (server.inGame() && server.onlineCount() == 0) ? MatchState.LOADING
                : server.inGame() ? MatchState.RUNNING : MatchState.WAITING;
        Set<UUID> placeholders = new java.util.HashSet<>();
        for (int i = 0; i < server.onlineCount(); i++) {
            placeholders.add(new UUID(0, i));
        }
        String map = server.stringProperty("map");
        return new MatchInfo(server.name(), server.name(), server.task(), "", map, state, placeholders, Set.of(),
                server.maxPlayers(), server.motd(), server.properties());
    }

    public @Nullable String stringProperty(String key) {
        Object value = this.properties.get(key);
        return value != null ? value.toString() : null;
    }

    public int intProperty(String key, int defaultValue) {
        return this.properties.get(key) instanceof Number number ? number.intValue() : defaultValue;
    }
}
