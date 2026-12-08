package de.fel1x.teamcrimx.crimxpaper.game;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.network.NetworkBridge;
import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Sends players from a game server to a random lobby with free slots (or the fallback). Lobbies
 * are the servers of tasks with {@code lobby: true} and of the configured lobby task.
 */
public final class LobbyTransfer {

    private LobbyTransfer() {
    }

    public static void send(Collection<UUID> players, String lobbyTask) {
        List<UUID> copy = List.copyOf(players);
        CrimxAPI.get().async(() -> {
            NetworkBridge network = CrimxAPI.get().network();
            List<ServerInfo> lobbies = network.getServers().stream()
                    .filter(server -> (server.lobby() || server.task().equalsIgnoreCase(lobbyTask)) && server.online()
                            && server.freeSlots() > 0)
                    .toList();
            for (UUID uniqueId : copy) {
                if (lobbies.isEmpty()) {
                    network.connectToFallback(uniqueId);
                } else {
                    network.connect(uniqueId, lobbies.get(ThreadLocalRandom.current().nextInt(lobbies.size())).name());
                }
            }
        });
    }

    public static void send(UUID player, String lobbyTask) {
        send(List.of(player), lobbyTask);
    }
}
