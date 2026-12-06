package de.fel1x.teamcrimx.crimxapi.match;

import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;

/**
 * Where a player has to go when they arrive on a game server. Written by whoever sends the player
 * (queue, server list, friends, party, JoinMe) right before the connect, taken by the game server
 * at login.
 *
 * @param matchId    the match, may not exist yet: then the server creates it from {@code variant}
 * @param variant    quick join variant of the match, used if the server has to create it
 * @param properties start values of a new match (mode, size, forced map, ...)
 */
public record MatchAssignment(UUID uniqueId, String server, String matchId, MatchRole role, String variant,
                              Map<String, Object> properties, long expiresAt) {

    public MatchAssignment {
        properties = Map.copyOf(properties);
    }

    public @Nullable String stringProperty(String key) {
        Object value = this.properties.get(key);
        return value != null ? value.toString() : null;
    }
}
