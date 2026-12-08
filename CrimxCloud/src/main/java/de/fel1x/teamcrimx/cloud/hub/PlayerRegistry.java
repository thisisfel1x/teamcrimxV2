package de.fel1x.teamcrimx.cloud.hub;

import de.fel1x.teamcrimx.cloud.protocol.PlayerSnapshot;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Every player on the network, reported by the proxies. Written only by the hub thread, readable
 * from everywhere.
 */
public final class PlayerRegistry {

    private final Map<UUID, PlayerSnapshot> players = new ConcurrentHashMap<>();

    void put(PlayerSnapshot player) {
        this.players.put(player.uniqueId(), player);
    }

    @Nullable PlayerSnapshot remove(UUID uniqueId) {
        return this.players.remove(uniqueId);
    }

    public @Nullable PlayerSnapshot get(UUID uniqueId) {
        return this.players.get(uniqueId);
    }

    public @Nullable PlayerSnapshot byName(String name) {
        for (PlayerSnapshot player : this.players.values()) {
            if (player.name().equalsIgnoreCase(name)) {
                return player;
            }
        }
        return null;
    }

    public List<PlayerSnapshot> all() {
        return this.players.values().stream().sorted(Comparator.comparing(PlayerSnapshot::name, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    public List<PlayerSnapshot> onServer(String server) {
        return this.all().stream().filter(player -> server.equalsIgnoreCase(player.server())).toList();
    }

    public List<PlayerSnapshot> onTask(String task) {
        return this.all().stream().filter(player -> task.equalsIgnoreCase(player.task())).toList();
    }

    public List<PlayerSnapshot> ofProxy(String proxy) {
        return this.all().stream().filter(player -> proxy.equalsIgnoreCase(player.proxy())).toList();
    }

    public int countOn(String server) {
        int count = 0;
        for (PlayerSnapshot player : this.players.values()) {
            if (server.equalsIgnoreCase(player.server())) {
                count++;
            }
        }
        return count;
    }

    public int size() {
        return this.players.size();
    }

    Collection<PlayerSnapshot> values() {
        return this.players.values();
    }
}
