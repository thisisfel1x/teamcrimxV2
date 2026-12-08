package de.fel1x.teamcrimx.cloud.protocol;

import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;

/**
 * A server (or proxy) as the controller knows it.
 *
 * @param taskServiceId   number of the server within its task ({@code Lobby-2} has 2)
 * @param lobby           players may be sent here on login and as fallback
 * @param startProperties values the server was requested with
 * @param state           what the server published, {@code null} before its first publish
 * @param onlineCount     players on the server, counted by the controller from the proxy events
 */
public record ServerSnapshot(String name, String task, int taskServiceId, Set<String> groups, ClientKind kind,
                             ServerLifecycle lifecycle, boolean lobby, String host, int port,
                             Map<String, Object> startProperties, @Nullable ServerState state, int onlineCount) {

    public ServerSnapshot {
        groups = Set.copyOf(groups);
        startProperties = Map.copyOf(startProperties);
    }

    public ServerSnapshot withLifecycle(ServerLifecycle lifecycle) {
        return new ServerSnapshot(this.name, this.task, this.taskServiceId, this.groups, this.kind, lifecycle, this.lobby,
                this.host, this.port, this.startProperties, this.state, this.onlineCount);
    }

    public ServerSnapshot withState(ServerState state) {
        return new ServerSnapshot(this.name, this.task, this.taskServiceId, this.groups, this.kind, this.lifecycle, this.lobby,
                this.host, this.port, this.startProperties, state, this.onlineCount);
    }

    public ServerSnapshot withOnlineCount(int onlineCount) {
        return new ServerSnapshot(this.name, this.task, this.taskServiceId, this.groups, this.kind, this.lifecycle, this.lobby,
                this.host, this.port, this.startProperties, this.state, onlineCount);
    }
}
