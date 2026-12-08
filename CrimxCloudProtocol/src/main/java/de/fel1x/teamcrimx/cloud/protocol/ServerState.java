package de.fel1x.teamcrimx.cloud.protocol;

import java.util.Map;

/**
 * What a server publishes about itself.
 *
 * @param joinable   {@code false} marks the server as "in game": nobody is sent to it anymore
 * @param properties custom values (simple types only: text, numbers, booleans)
 */
public record ServerState(String motd, int maxPlayers, boolean joinable, Map<String, Object> properties) {

    public static final ServerState INITIAL = new ServerState("", 0, false, Map.of());

    public ServerState {
        properties = Map.copyOf(properties);
    }
}
