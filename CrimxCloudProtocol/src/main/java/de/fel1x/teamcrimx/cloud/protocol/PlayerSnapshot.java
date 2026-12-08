package de.fel1x.teamcrimx.cloud.protocol;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A player on the network.
 *
 * @param server   server the player is on, {@code null} while connecting
 * @param task     task of that server
 * @param joinedAt when the player joined the network (epoch millis)
 */
public record PlayerSnapshot(UUID uniqueId, String name, String proxy, @Nullable String server, @Nullable String task,
                             long joinedAt) {

    public PlayerSnapshot withServer(String server, @Nullable String task) {
        return new PlayerSnapshot(this.uniqueId, this.name, this.proxy, server, task, this.joinedAt);
    }
}
