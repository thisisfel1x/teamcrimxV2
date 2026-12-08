package de.fel1x.teamcrimx.cloud.protocol;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Everything the controller, the proxy and the servers send each other over the hub. Every
 * message is one JSON text frame: {@code {"type": "<record name>", "data": {...}}}.
 * <p>
 * Chat components travel as Adventure JSON ({@code GsonComponentSerializer}), so this module needs
 * no Adventure dependency.
 */
public sealed interface Packet {

    /** Bumped whenever a packet changes incompatibly; the controller rejects other versions */
    int PROTOCOL_VERSION = 1;

    // ---------------------------------------------------------------- handshake

    /**
     * First message of a client after connecting (the token is sent as HTTP header).
     *
     * @param ready   the server has finished starting ({@link Ready} was sent before a reconnect)
     * @param state   last published state of a server, so the controller learns it again after a reconnect
     * @param players players currently connected to a proxy (empty for servers)
     */
    record Hello(int protocol, ClientKind kind, String name, boolean ready, @Nullable ServerState state,
                 List<PlayerSnapshot> players) implements Packet {
    }

    /** Answer to {@link Hello}: the whole registry. Updates follow as single packets */
    record Welcome(List<ServerSnapshot> servers, List<PlayerSnapshot> players) implements Packet {
    }

    /** Answer to {@link Hello} if the client may not connect; the connection is closed afterwards */
    record Rejected(String reason) implements Packet {
    }

    // ---------------------------------------------------------------- servers

    /**
     * The server has finished starting and accepts players (first tick after "Done"). Until then
     * it counts as starting. Motd and slots are the defaults of the server, used as long as its
     * plugins published nothing.
     */
    record Ready(String motd, int maxPlayers) implements Packet {
    }

    /** The server stops by itself (end of a round, idle); not a crash */
    record Stopping() implements Packet {
    }

    /** A server publishes motd, slots, joinable and its custom properties */
    record PublishState(ServerState state) implements Packet {
    }

    /** A server was created or changed */
    record ServerUpdate(ServerSnapshot server) implements Packet {
    }

    /** A server was stopped and removed */
    record ServerRemoved(String name) implements Packet {
    }

    /** Request to create and start a server of a task; answered by {@link StartServerResult} */
    record StartServer(long requestId, String task, Map<String, Object> properties) implements Packet {
    }

    /**
     * @param server name of the new server, {@code null} if it could not be created
     * @param error  reason if {@code server} is {@code null}
     */
    record StartServerResult(long requestId, @Nullable String server, @Nullable String error) implements Packet {
    }

    /** Starts a server that was created but not started yet */
    record StartPrepared(String server) implements Packet {
    }

    /** Short message for the plugins of one server ({@code NetworkBridge#sendServerMessage}) */
    record ServerMessage(String target, String channel, Map<String, String> payload) implements Packet {
    }

    // ---------------------------------------------------------------- players

    /** A player joined the network (proxy to controller, controller to everybody) */
    record PlayerConnected(PlayerSnapshot player) implements Packet {
    }

    /** A player left the network */
    record PlayerDisconnected(UUID uniqueId) implements Packet {
    }

    /**
     * A player moved to another server. The proxy sends the server, the controller adds the task.
     */
    record PlayerSwitched(UUID uniqueId, String server, @Nullable String task) implements Packet {
    }

    /**
     * Chat message for one player or, without target, for everybody on the network.
     *
     * @param component Adventure JSON
     */
    record ChatMessage(@Nullable UUID target, String component) implements Packet {
    }

    /** Sends a player to a server; without server to a lobby chosen by the proxy */
    record Connect(UUID uniqueId, @Nullable String server) implements Packet {
    }

    /** @param component reason as Adventure JSON */
    record Kick(UUID uniqueId, String component) implements Packet {
    }

    // ---------------------------------------------------------------- proxy and controller

    /**
     * Proxy to controller: a player runs a cloud command ({@code /cloud ...}). The proxy has
     * checked the permission; the output comes back as {@link CommandOutput}.
     */
    record CommandRequest(UUID sender, String senderName, String line) implements Packet {
    }

    /** Controller to proxy: one line of command output for a player */
    record CommandOutput(UUID target, String line) implements Packet {
    }

    /** Proxy to controller: tab completion of a cloud command, the last word is being typed */
    record CompleteRequest(long requestId, String line) implements Packet {
    }

    record CompleteResult(long requestId, List<String> candidates) implements Packet {
    }

    /**
     * Controller to proxies: maintenance of the whole network and of single tasks; only players
     * with the bypass permission may join.
     */
    record Maintenance(boolean network, Set<String> tasks) implements Packet {
    }
}
