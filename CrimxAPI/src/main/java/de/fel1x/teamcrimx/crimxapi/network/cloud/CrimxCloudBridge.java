package de.fel1x.teamcrimx.crimxapi.network.cloud;

import de.fel1x.teamcrimx.cloud.protocol.ClientKind;
import de.fel1x.teamcrimx.cloud.protocol.CloudEnvironment;
import de.fel1x.teamcrimx.cloud.protocol.Packet;
import de.fel1x.teamcrimx.cloud.protocol.PlayerSnapshot;
import de.fel1x.teamcrimx.cloud.protocol.ServerDescriptor;
import de.fel1x.teamcrimx.cloud.protocol.ServerLifecycle;
import de.fel1x.teamcrimx.cloud.protocol.ServerSnapshot;
import de.fel1x.teamcrimx.cloud.protocol.ServerState;
import de.fel1x.teamcrimx.cloud.protocol.client.CloudClient;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.network.NetworkBridge;
import de.fel1x.teamcrimx.crimxapi.network.NetworkListener;
import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;
import de.fel1x.teamcrimx.crimxapi.user.NetworkUser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * {@link NetworkBridge} of the own cloud system (CrimxCloud).
 * <p>
 * The controller pushes its whole registry (servers and players) after connecting and every change
 * afterwards, so all queries are answered from memory and never wait for the network. Only
 * {@link #startServer} waits for the answer of the controller. Who this server is comes from the
 * descriptor file the controller wrote before starting the process.
 */
public class CrimxCloudBridge implements NetworkBridge {

    private static final long START_TIMEOUT_SECONDS = 15L;

    private final Logger logger;
    private final ServerDescriptor self;
    private final CloudClient client;
    private final Map<String, ServerSnapshot> servers = new ConcurrentHashMap<>();
    private final Map<UUID, PlayerSnapshot> players = new ConcurrentHashMap<>();
    private final Map<Long, CompletableFuture<Packet.StartServerResult>> pendingStarts = new ConcurrentHashMap<>();
    private final AtomicLong requestIds = new AtomicLong();
    private final List<NetworkListener> listeners = new CopyOnWriteArrayList<>();
    private final Map<String, List<Consumer<Map<String, String>>>> messageListeners = new ConcurrentHashMap<>();

    private volatile ServerState state = ServerState.INITIAL;
    private volatile boolean published;
    private volatile boolean ready;

    /**
     * Reads the environment of this process and connects to the hub in the background.
     *
     * @throws IllegalStateException if the process was not started by CrimxCloud
     */
    public CrimxCloudBridge(Logger logger) {
        this.logger = logger;
        CloudEnvironment environment = CloudEnvironment.load();
        this.self = environment.descriptor();
        this.client = new CloudClient(environment.hub(), environment.token(), this::hello, this::handle, logger);
        this.client.start();
    }

    /** @return {@code true} if this process was started by CrimxCloud */
    public static boolean isAvailable() {
        return CloudEnvironment.isPresent();
    }

    /**
     * Tells the controller that the server stops by itself and closes the hub connection. Without
     * it a stop looks like a crash.
     */
    public void close() {
        this.client.send(new Packet.Stopping());
        this.client.close();
        this.listeners.clear();
    }

    /**
     * The server has finished starting and accepts players; until then it counts as starting.
     *
     * @param motd       default description of the server, until its plugins publish one
     * @param maxPlayers default slots
     */
    public void markReady(String motd, int maxPlayers) {
        this.ready = true;
        this.client.send(new Packet.Ready(motd, maxPlayers));
    }

    /** @return {@code true} if the task of this server is a lobby */
    public boolean isLobby() {
        return this.self.lobby();
    }

    private Packet.Hello hello() {
        return new Packet.Hello(Packet.PROTOCOL_VERSION, ClientKind.SERVER, this.self.name(), this.ready,
                this.published ? this.state : null, List.of());
    }

    // ---------------------------------------------------------------- packets (network thread)

    private void handle(Packet packet) {
        switch (packet) {
            case Packet.Welcome(List<ServerSnapshot> servers, List<PlayerSnapshot> players) -> {
                this.servers.clear();
                servers.forEach(server -> this.servers.put(server.name(), server));
                this.players.clear();
                players.forEach(player -> this.players.put(player.uniqueId(), player));
            }
            case Packet.ServerUpdate(ServerSnapshot server) -> this.servers.put(server.name(), server);
            case Packet.ServerRemoved(String name) -> this.servers.remove(name);
            case Packet.PlayerConnected(PlayerSnapshot player) -> {
                this.players.put(player.uniqueId(), player);
                this.listeners.forEach(listener -> this.notify(() -> listener.onNetworkJoin(player.uniqueId())));
            }
            case Packet.PlayerDisconnected(UUID uniqueId) -> {
                this.players.remove(uniqueId);
                this.listeners.forEach(listener -> this.notify(() -> listener.onNetworkQuit(uniqueId)));
            }
            case Packet.PlayerSwitched(UUID uniqueId, String server, String task) -> {
                this.players.computeIfPresent(uniqueId, (key, player) -> player.withServer(server, task));
                String taskName = task != null ? task : "";
                this.listeners.forEach(listener -> this.notify(() -> listener.onServerSwitch(uniqueId, server, taskName)));
            }
            case Packet.ServerMessage(String target, String channel, Map<String, String> payload) -> {
                List<Consumer<Map<String, String>>> receivers = this.messageListeners.get(channel);
                if (receivers != null) {
                    Map<String, String> view = Map.copyOf(payload);
                    receivers.forEach(receiver -> this.notify(() -> receiver.accept(view)));
                }
            }
            case Packet.StartServerResult result -> {
                CompletableFuture<Packet.StartServerResult> future = this.pendingStarts.remove(result.requestId());
                if (future != null) {
                    future.complete(result);
                }
            }
            case Packet.Rejected(String reason) -> this.logger.severe("CrimxCloud rejected this server: " + reason);
            default -> {
                // packets for the proxy or the controller
            }
        }
    }

    // a broken listener must not break the connection
    private void notify(Runnable call) {
        try {
            call.run();
        } catch (RuntimeException exception) {
            this.logger.log(Level.WARNING, "A network listener failed", exception);
        }
    }

    // ---------------------------------------------------------------- players

    @Override
    public boolean isOnline(UUID uniqueId) {
        return this.players.containsKey(uniqueId);
    }

    @Override
    public @Nullable String getName(UUID uniqueId) {
        PlayerSnapshot player = this.players.get(uniqueId);
        if (player != null) {
            return player.name();
        }
        NetworkUser user = CrimxAPI.get().users().find(uniqueId);
        return user != null ? user.name() : null;
    }

    @Override
    public @Nullable UUID getUniqueId(String name) {
        for (PlayerSnapshot player : this.players.values()) {
            if (player.name().equalsIgnoreCase(name)) {
                return player.uniqueId();
            }
        }
        return CrimxAPI.get().users().findUniqueId(name);
    }

    @Override
    public @Nullable String getServerName(UUID uniqueId) {
        PlayerSnapshot player = this.players.get(uniqueId);
        return player != null ? player.server() : null;
    }

    @Override
    public @Nullable String getTaskName(UUID uniqueId) {
        PlayerSnapshot player = this.players.get(uniqueId);
        return player != null ? player.task() : null;
    }

    @Override
    public void sendMessage(UUID uniqueId, Component message) {
        if (this.isOnline(uniqueId)) {
            this.client.send(new Packet.ChatMessage(uniqueId, GsonComponentSerializer.gson().serialize(message)));
        }
    }

    @Override
    public void broadcastMessage(Component message) {
        this.client.send(new Packet.ChatMessage(null, GsonComponentSerializer.gson().serialize(message)));
    }

    @Override
    public void connect(UUID uniqueId, String serverName) {
        this.client.send(new Packet.Connect(uniqueId, serverName));
    }

    @Override
    public void connectToFallback(UUID uniqueId) {
        this.client.send(new Packet.Connect(uniqueId, null));
    }

    @Override
    public Component getDisplayName(UUID uniqueId) {
        String name = this.getName(uniqueId);
        return Component.text(name != null ? name : "Unbekannt", NamedTextColor.YELLOW);
    }

    // ---------------------------------------------------------------- servers

    @Override
    public String getCurrentServerName() {
        return this.self.name();
    }

    @Override
    public String getCurrentTaskName() {
        return this.self.task();
    }

    @Override
    public List<ServerInfo> getServers() {
        List<ServerInfo> result = new ArrayList<>();
        for (ServerSnapshot server : this.servers.values()) {
            if (server.kind() == ClientKind.SERVER) {
                result.add(toServerInfo(server));
            }
        }
        return result;
    }

    @Override
    public @Nullable String startServer(String taskName, Map<String, Object> properties) {
        long requestId = this.requestIds.incrementAndGet();
        CompletableFuture<Packet.StartServerResult> future = new CompletableFuture<>();
        this.pendingStarts.put(requestId, future);
        if (!this.client.send(new Packet.StartServer(requestId, taskName, properties))) {
            this.pendingStarts.remove(requestId);
            return null;
        }
        try {
            Packet.StartServerResult result = future.get(START_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (result.server() == null) {
                this.logger.warning("CrimxCloud could not start a server of " + taskName + ": " + result.error());
            }
            return result.server();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return null;
        } catch (ExecutionException | TimeoutException exception) {
            this.logger.warning("No answer from CrimxCloud for the start of " + taskName);
            return null;
        } finally {
            this.pendingStarts.remove(requestId);
        }
    }

    @Override
    public void startPreparedServer(String serverName) {
        this.client.send(new Packet.StartPrepared(serverName));
    }

    @Override
    public Map<String, Object> getStartProperties() {
        return this.self.startProperties();
    }

    @Override
    public void publishServerState(String motd, int maxPlayers, boolean joinable, Map<String, Object> properties) {
        this.state = new ServerState(motd, maxPlayers, joinable, properties);
        this.published = true;
        this.client.send(new Packet.PublishState(this.state));
    }

    @Override
    public boolean isJoinable() {
        return this.published && this.state.joinable();
    }

    // ---------------------------------------------------------------- server messages

    @Override
    public void sendServerMessage(String serverName, String channel, Map<String, String> payload) {
        this.client.send(new Packet.ServerMessage(serverName, channel, Map.copyOf(payload)));
    }

    @Override
    public void addServerMessageListener(String channel, Consumer<Map<String, String>> listener) {
        this.messageListeners.computeIfAbsent(channel, key -> new CopyOnWriteArrayList<>()).add(listener);
    }

    @Override
    public void addListener(NetworkListener listener) {
        this.listeners.add(listener);
    }

    @Override
    public void removeListener(NetworkListener listener) {
        this.listeners.remove(listener);
    }

    // ---------------------------------------------------------------- conversion

    private static ServerInfo toServerInfo(ServerSnapshot server) {
        // requested properties first, published ones win
        // until its plugins publish, the controller keeps the defaults of the ready server (joinable, not in game)
        ServerState published = server.state();
        Map<String, Object> properties = new HashMap<>(server.startProperties());
        if (published != null) {
            properties.putAll(published.properties());
        }
        ServerLifecycle lifecycle = server.lifecycle();
        return new ServerInfo(server.name(), server.task(), server.taskServiceId(), server.groups(), server.lobby(),
                lifecycle == ServerLifecycle.ONLINE,
                lifecycle == ServerLifecycle.STARTING,
                lifecycle == ServerLifecycle.PREPARED,
                lifecycle == ServerLifecycle.ONLINE && published != null && !published.joinable(),
                server.onlineCount(), published != null ? published.maxPlayers() : 0,
                published != null ? published.motd() : "", Map.copyOf(properties));
    }
}
