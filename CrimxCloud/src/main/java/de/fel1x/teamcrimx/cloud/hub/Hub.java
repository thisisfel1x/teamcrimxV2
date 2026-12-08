package de.fel1x.teamcrimx.cloud.hub;

import de.fel1x.teamcrimx.cloud.CrimxCloud;
import de.fel1x.teamcrimx.cloud.command.CommandSource;
import de.fel1x.teamcrimx.cloud.protocol.ClientKind;
import de.fel1x.teamcrimx.cloud.protocol.Packet;
import de.fel1x.teamcrimx.cloud.protocol.PacketCodec;
import de.fel1x.teamcrimx.cloud.protocol.PlayerSnapshot;
import de.fel1x.teamcrimx.cloud.protocol.ServerLifecycle;
import de.fel1x.teamcrimx.cloud.protocol.ServerSnapshot;
import de.fel1x.teamcrimx.cloud.protocol.ServerState;
import de.fel1x.teamcrimx.cloud.server.CloudServer;
import de.fel1x.teamcrimx.cloud.server.ServerListener;
import de.fel1x.teamcrimx.cloud.task.Task;
import io.javalin.Javalin;
import io.javalin.http.UnauthorizedResponse;
import io.javalin.websocket.WsContext;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The WebSocket hub ({@code ws://127.0.0.1:<port>/hub}): servers and proxies connect with the hub
 * token, say who they are and receive the registry. The hub routes messages between them and
 * keeps the player registry.
 * <p>
 * All state is changed on one thread ({@code hub}), so nothing here needs locks; Jetty callbacks
 * and server events only hand work over to it.
 */
public final class Hub implements ServerListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(Hub.class);
    private static final String HOST = "127.0.0.1";
    private static final long HELLO_TIMEOUT_SECONDS = 10L;
    private static final int CLOSE_REJECTED = 4001;
    private static final int CLOSE_REPLACED = 4002;
    private static final long UPDATE_DELAY_MILLIS = 100L;

    private final CrimxCloud cloud;
    private final byte[] token;
    private final PlayerRegistry players = new PlayerRegistry();
    private final ScheduledExecutorService loop = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().name("hub").daemon().factory());
    private final Map<String, Connection> bySession = new HashMap<>();
    private final Map<String, Connection> byServer = new HashMap<>();
    /** servers changed since the last update was sent (hub thread only) */
    private final Map<String, CloudServer> dirty = new java.util.LinkedHashMap<>();
    private boolean flushScheduled;
    private @Nullable Javalin app;

    /** One WebSocket connection; {@link #name} is set once its hello was accepted */
    private static final class Connection {
        private final WsContext context;
        private @Nullable String name;
        private @Nullable ClientKind kind;

        private Connection(WsContext context) {
            this.context = context;
        }

        private boolean isProxy() {
            return this.kind == ClientKind.PROXY;
        }
    }

    public Hub(CrimxCloud cloud) {
        this.cloud = cloud;
        this.token = cloud.secrets().hubToken().getBytes(StandardCharsets.UTF_8);
    }

    public void start() {
        this.app = Javalin.create(config -> {
            config.startup.showJavalinBanner = false;
            config.startup.showOldJavalinVersionWarning = false;
            config.concurrency.useVirtualThreads = true;
            config.jetty.modifyWebSocketServletFactory(factory -> {
                factory.setMaxTextMessageSize(PacketCodec.MAX_FRAME_CHARS);
                factory.setIdleTimeout(Duration.ofSeconds(45));
            });
            // the token is checked before the upgrade, a wrong one never gets a WebSocket
            config.routes.wsBeforeUpgrade("/hub", ctx -> {
                if (!this.isValidToken(ctx.header("Authorization"))) {
                    LOGGER.warn("Hub connection with a wrong token from {}", ctx.ip());
                    throw new UnauthorizedResponse();
                }
            });
            config.routes.ws("/hub", ws -> {
                ws.onConnect(ctx -> {
                    ctx.enableAutomaticPings(15, TimeUnit.SECONDS);
                    this.loop.execute(() -> this.connected(ctx));
                });
                ws.onMessage(ctx -> {
                    String text = ctx.message();
                    this.loop.execute(() -> this.message(ctx, text));
                });
                ws.onClose(ctx -> this.loop.execute(() -> this.closed(ctx)));
                ws.onError(ctx -> LOGGER.debug("Hub connection error", ctx.error()));
            });
        }).start(this.cloud.config().hubHost(), this.cloud.config().hubPort());
        this.cloud.servers().addListener(this);
        this.cloud.tasks().addTaskListener(this::pushMaintenance);
        LOGGER.info("Hub listens on {}:{}", this.cloud.config().hubHost(), this.cloud.config().hubPort());
    }

    public void stop() {
        if (this.app != null) {
            this.app.stop();
        }
        this.loop.shutdownNow();
    }

    private boolean isValidToken(@Nullable String header) {
        if (header == null || !header.startsWith("Bearer ")) {
            return false;
        }
        // constant time, the comparison must not reveal how much of the token was right
        return MessageDigest.isEqual(this.token, header.substring("Bearer ".length()).getBytes(StandardCharsets.UTF_8));
    }

    // ---------------------------------------------------------------- connections (hub thread)

    private void connected(WsContext context) {
        Connection connection = new Connection(context);
        this.bySession.put(context.sessionId(), connection);
        this.loop.schedule(() -> {
            if (connection.name == null && this.bySession.get(context.sessionId()) == connection) {
                this.reject(connection, "Kein Hello erhalten");
            }
        }, HELLO_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    private void closed(WsContext context) {
        Connection connection = this.bySession.remove(context.sessionId());
        if (connection == null || connection.name == null) {
            return;
        }
        String key = key(connection.name);
        if (this.byServer.get(key) == connection) {
            this.byServer.remove(key);
            LOGGER.info("{} disconnected from the hub", connection.name);
            if (connection.isProxy()) {
                this.removePlayersOf(connection.name);
            }
        }
    }

    private void reject(Connection connection, String reason) {
        LOGGER.warn("Hub connection rejected: {}", reason);
        this.send(connection, new Packet.Rejected(reason));
        connection.context.closeSession(CLOSE_REJECTED, reason);
    }

    // ---------------------------------------------------------------- packets (hub thread)

    private void message(WsContext context, String text) {
        Connection connection = this.bySession.get(context.sessionId());
        if (connection == null) {
            return;
        }
        Packet packet;
        try {
            packet = PacketCodec.decode(text);
        } catch (RuntimeException exception) {
            LOGGER.warn("Invalid packet from {}: {}", connection.name != null ? connection.name : "unknown", exception.getMessage());
            return;
        }
        if (connection.name == null) {
            if (packet instanceof Packet.Hello hello) {
                this.hello(connection, hello);
            } else {
                this.reject(connection, "Zuerst Hello senden");
            }
            return;
        }
        try {
            if (connection.isProxy()) {
                this.fromProxy(connection, packet);
            } else {
                this.fromServer(connection, packet);
            }
        } catch (RuntimeException exception) {
            LOGGER.error("Packet {} of {} failed", packet.getClass().getSimpleName(), connection.name, exception);
        }
    }

    private void hello(Connection connection, Packet.Hello hello) {
        if (hello.protocol() != Packet.PROTOCOL_VERSION) {
            this.reject(connection, "Protokoll " + hello.protocol() + " statt " + Packet.PROTOCOL_VERSION
                    + " - CrimxAPI-Plugin und CrimxCloud aktualisieren");
            return;
        }
        CloudServer server = hello.name() != null ? this.cloud.servers().server(hello.name()) : null;
        if (server == null) {
            // only processes this controller started may join
            this.reject(connection, "Unbekannter Server " + hello.name());
            return;
        }
        boolean proxy = server.task().isProxy();
        if ((hello.kind() == ClientKind.PROXY) != proxy) {
            this.reject(connection, server.name() + " meldet sich als " + hello.kind());
            return;
        }
        Connection previous = this.byServer.get(key(server.name()));
        if (previous != null && previous != connection) {
            this.bySession.remove(previous.context.sessionId());
            previous.context.closeSession(CLOSE_REPLACED, "Neue Verbindung");
        }
        connection.name = server.name();
        connection.kind = hello.kind();
        this.byServer.put(key(server.name()), connection);

        if (proxy) {
            this.replacePlayersOf(server.name(), hello.players() != null ? hello.players() : List.of());
        }
        this.send(connection, new Packet.Welcome(this.snapshots(), this.players.all()));
        if (proxy) {
            this.send(connection, this.maintenancePacket());
        }
        // a Paper server is online once it is done starting (Ready), a proxy as soon as it connects
        if (server.lifecycle() != ServerLifecycle.STOPPING && (proxy || hello.ready())) {
            server.setLifecycle(ServerLifecycle.ONLINE);
        }
        if (hello.state() != null) {
            server.setState(hello.state());
        }
        this.cloud.servers().fireChanged(server);
        LOGGER.info("{} connected to the hub", server.name());
        if (server.isRestartWhenConnected()) {
            LOGGER.info("{} has written its default config, restarting it once to apply the network settings", server.name());
            this.cloud.servers().restart(server.name());
        }
    }

    private void fromServer(Connection connection, Packet packet) {
        switch (packet) {
            case Packet.Ready(String motd, int maxPlayers) -> {
                CloudServer server = this.cloud.servers().server(connection.name);
                if (server != null && server.lifecycle() != ServerLifecycle.STOPPING) {
                    server.setLifecycle(ServerLifecycle.ONLINE);
                    if (server.state() == null) {
                        // like a fresh server under CloudNet: its own slots and motd, joinable, not in game
                        server.setState(new ServerState(motd != null ? motd : "", maxPlayers, true, Map.of()));
                    }
                    this.cloud.servers().fireChanged(server);
                    LOGGER.info("{} is ready", server.name());
                }
            }
            case Packet.Stopping ignored -> {
                CloudServer server = this.cloud.servers().server(connection.name);
                if (server != null) {
                    server.markStopping();
                    this.cloud.servers().fireChanged(server);
                }
            }
            case Packet.PublishState(ServerState state) -> {
                CloudServer server = this.cloud.servers().server(connection.name);
                if (server != null && state != null) {
                    server.setState(state);
                    this.cloud.servers().fireChanged(server);
                }
            }
            case Packet.StartServer(long requestId, String taskName, Map<String, Object> properties) ->
                    this.send(connection, this.startServer(requestId, taskName, properties));
            case Packet.StartPrepared(String name) -> this.cloud.servers().startPrepared(name);
            case Packet.ServerMessage message -> this.routeServerMessage(message);
            case Packet.ChatMessage message -> {
                if (message.target() == null) {
                    this.toProxies(message);
                } else {
                    this.toProxyOf(message.target(), message);
                }
            }
            case Packet.Connect connect -> this.toProxyOf(connect.uniqueId(), connect);
            case Packet.Kick kick -> this.toProxyOf(kick.uniqueId(), kick);
            default -> LOGGER.debug("Ignoring {} from {}", packet.getClass().getSimpleName(), connection.name);
        }
    }

    private void fromProxy(Connection connection, Packet packet) {
        switch (packet) {
            case Packet.PlayerConnected(PlayerSnapshot player) -> {
                PlayerSnapshot registered = new PlayerSnapshot(player.uniqueId(), player.name(), connection.name,
                        player.server(), this.taskOf(player.server()), player.joinedAt());
                this.players.put(registered);
                this.broadcast(new Packet.PlayerConnected(registered));
                this.updateCount(registered.server());
            }
            case Packet.PlayerDisconnected(UUID uniqueId) -> {
                PlayerSnapshot removed = this.players.remove(uniqueId);
                if (removed != null) {
                    this.broadcast(new Packet.PlayerDisconnected(uniqueId));
                    this.updateCount(removed.server());
                }
            }
            case Packet.PlayerSwitched(UUID uniqueId, String server, String ignored) -> {
                PlayerSnapshot player = this.players.get(uniqueId);
                if (player == null || server == null) {
                    return;
                }
                String task = this.taskOf(server);
                this.players.put(player.withServer(server, task));
                this.broadcast(new Packet.PlayerSwitched(uniqueId, server, task));
                this.updateCount(player.server());
                this.updateCount(server);
            }
            case Packet.ServerMessage message -> this.routeServerMessage(message);
            case Packet.CommandRequest(UUID sender, String senderName, String line) ->
                    this.runCommand(connection, sender, senderName, line);
            case Packet.CompleteRequest(long requestId, String line) ->
                    this.send(connection, new Packet.CompleteResult(requestId, this.complete(line)));
            default -> this.fromServer(connection, packet);
        }
    }

    // ---------------------------------------------------------------- cloud commands of the proxy

    // own thread: a command may take a while (files, downloads), the hub must keep routing
    private void runCommand(Connection proxy, UUID sender, String senderName, String line) {
        if (sender == null || line == null) {
            return;
        }
        LOGGER.info("{} runs '{}' on {}", senderName, line, proxy.name);
        CommandSource source = new CommandSource() {
            @Override
            public String name() {
                return senderName + " (" + proxy.name + ")";
            }

            @Override
            public void send(String message) {
                Hub.this.loop.execute(() -> Hub.this.send(proxy, new Packet.CommandOutput(sender, message)));
            }
        };
        Thread.ofVirtual().name("command-" + senderName).start(() -> this.cloud.commands().dispatch(source, line));
    }

    private List<String> complete(@Nullable String line) {
        List<String> words = new ArrayList<>(List.of((line != null ? line : "").stripLeading().split(" ", -1)));
        String last = words.getLast().toLowerCase(Locale.ROOT);
        return this.cloud.commands().complete(words).stream()
                .filter(candidate -> candidate.toLowerCase(Locale.ROOT).startsWith(last))
                .limit(100)
                .toList();
    }

    private Packet.Maintenance maintenancePacket() {
        Set<String> tasks = new HashSet<>();
        for (Task task : this.cloud.tasks().tasks()) {
            if (task.maintenance()) {
                tasks.add(task.name());
            }
        }
        return new Packet.Maintenance(this.cloud.network().maintenance(), tasks);
    }

    private Packet.StartServerResult startServer(long requestId, String taskName, @Nullable Map<String, Object> properties) {
        Task task = taskName != null ? this.cloud.tasks().task(taskName) : null;
        if (task == null) {
            return new Packet.StartServerResult(requestId, null, "Unbekannter Task " + taskName);
        }
        try {
            CloudServer server = this.cloud.servers().start(task, properties != null ? properties : Map.of());
            return new Packet.StartServerResult(requestId, server.name(), null);
        } catch (IllegalStateException exception) {
            return new Packet.StartServerResult(requestId, null, exception.getMessage());
        }
    }

    private void routeServerMessage(Packet.ServerMessage message) {
        Connection target = message.target() != null ? this.byServer.get(key(message.target())) : null;
        if (target == null) {
            LOGGER.debug("Server message on {} for {} dropped, not connected", message.channel(), message.target());
            return;
        }
        this.send(target, message);
    }

    // ---------------------------------------------------------------- players (hub thread)

    private void replacePlayersOf(String proxy, List<PlayerSnapshot> reported) {
        Set<UUID> present = new HashSet<>();
        Set<String> touched = new HashSet<>();
        for (PlayerSnapshot player : reported) {
            present.add(player.uniqueId());
            PlayerSnapshot registered = new PlayerSnapshot(player.uniqueId(), player.name(), proxy, player.server(),
                    this.taskOf(player.server()), player.joinedAt());
            PlayerSnapshot old = this.players.get(player.uniqueId());
            this.players.put(registered);
            if (old == null) {
                this.broadcast(new Packet.PlayerConnected(registered));
            } else if (registered.server() != null && !registered.server().equals(old.server())) {
                this.broadcast(new Packet.PlayerSwitched(registered.uniqueId(), registered.server(), registered.task()));
            }
            touched.add(registered.server());
            if (old != null) {
                touched.add(old.server());
            }
        }
        for (PlayerSnapshot player : this.players.ofProxy(proxy)) {
            if (!present.contains(player.uniqueId())) {
                this.players.remove(player.uniqueId());
                this.broadcast(new Packet.PlayerDisconnected(player.uniqueId()));
                touched.add(player.server());
            }
        }
        touched.forEach(this::updateCount);
    }

    private void removePlayersOf(String proxy) {
        this.replacePlayersOf(proxy, List.of());
    }

    private void updateCount(@Nullable String serverName) {
        if (serverName == null) {
            return;
        }
        CloudServer server = this.cloud.servers().server(serverName);
        if (server != null) {
            int count = this.players.countOn(server.name());
            if (count != server.onlineCount()) {
                server.setOnlineCount(count);
                this.cloud.servers().fireChanged(server);
            }
        }
    }

    private @Nullable String taskOf(@Nullable String serverName) {
        CloudServer server = serverName != null ? this.cloud.servers().server(serverName) : null;
        return server != null ? server.task().name() : null;
    }

    // ---------------------------------------------------------------- server events (any thread)

    // changes come in bursts (player counts, states): every server is sent at most every 100 ms
    @Override
    public void changed(CloudServer server) {
        this.loop.execute(() -> {
            this.dirty.put(key(server.name()), server);
            if (!this.flushScheduled) {
                this.flushScheduled = true;
                this.loop.schedule(this::flushUpdates, UPDATE_DELAY_MILLIS, TimeUnit.MILLISECONDS);
            }
        });
    }

    private void flushUpdates() {
        this.flushScheduled = false;
        for (CloudServer server : this.dirty.values()) {
            this.broadcast(new Packet.ServerUpdate(server.snapshot(HOST)));
        }
        this.dirty.clear();
    }

    @Override
    public void removed(CloudServer server) {
        this.loop.execute(() -> {
            CloudServer pending = this.dirty.get(key(server.name()));
            if (pending == server) {
                this.dirty.remove(key(server.name()));
            }
            this.broadcast(new Packet.ServerRemoved(server.name()));
            Connection connection = this.byServer.remove(key(server.name()));
            if (connection != null) {
                this.bySession.remove(connection.context.sessionId());
                connection.context.closeSession();
                if (connection.isProxy()) {
                    this.removePlayersOf(server.name());
                }
            }
        });
    }

    // ---------------------------------------------------------------- sending (hub thread)

    private void send(Connection connection, Packet packet) {
        try {
            connection.context.send(PacketCodec.encode(packet));
        } catch (RuntimeException exception) {
            LOGGER.debug("Could not send to {}", connection.name, exception);
        }
    }

    private void broadcast(Packet packet) {
        String text = PacketCodec.encode(packet);
        for (Connection connection : this.byServer.values()) {
            try {
                connection.context.send(text);
            } catch (RuntimeException exception) {
                LOGGER.debug("Could not send to {}", connection.name, exception);
            }
        }
    }

    private void toProxies(Packet packet) {
        for (Connection connection : List.copyOf(this.byServer.values())) {
            if (connection.isProxy()) {
                this.send(connection, packet);
            }
        }
    }

    private void toProxyOf(UUID uniqueId, Packet packet) {
        PlayerSnapshot player = this.players.get(uniqueId);
        Connection proxy = player != null ? this.byServer.get(key(player.proxy())) : null;
        if (proxy != null) {
            this.send(proxy, packet);
        }
    }

    private List<ServerSnapshot> snapshots() {
        List<ServerSnapshot> snapshots = new ArrayList<>();
        for (CloudServer server : this.cloud.servers().servers()) {
            snapshots.add(server.snapshot(HOST));
        }
        return snapshots;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    // ---------------------------------------------------------------- API for commands and panel (any thread)

    public PlayerRegistry players() {
        return this.players;
    }

    /** @return names of the servers and proxies connected to the hub */
    public Set<String> connectedNames() {
        return this.call(() -> {
            Set<String> names = new HashSet<>();
            this.byServer.values().forEach(connection -> names.add(connection.name));
            return names;
        });
    }

    /** Sends the current maintenance settings to every proxy */
    public void pushMaintenance() {
        this.loop.execute(() -> this.toProxies(this.maintenancePacket()));
    }

    /** Sends the player to a server, {@code null} = the emptiest lobby */
    public void connect(UUID uniqueId, @Nullable String server) {
        this.loop.execute(() -> this.toProxyOf(uniqueId, new Packet.Connect(uniqueId, server)));
    }

    /** @param component chat component as JSON */
    public void kick(UUID uniqueId, String component) {
        this.loop.execute(() -> this.toProxyOf(uniqueId, new Packet.Kick(uniqueId, component)));
    }

    /** @param component chat component as JSON, to every player of the network */
    public void broadcastChat(String component) {
        this.loop.execute(() -> this.toProxies(new Packet.ChatMessage(null, component)));
    }

    /** @param component chat component as JSON */
    public void message(UUID uniqueId, String component) {
        this.loop.execute(() -> this.toProxyOf(uniqueId, new Packet.ChatMessage(uniqueId, component)));
    }

    private <T> T call(java.util.function.Supplier<T> supplier) {
        CompletableFuture<T> future = new CompletableFuture<>();
        this.loop.execute(() -> future.complete(supplier.get()));
        try {
            return future.get(5, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for the hub", exception);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException exception) {
            throw new IllegalStateException("The hub did not answer", exception);
        }
    }
}
