package de.fel1x.teamcrimx.cloud.proxy;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import com.velocitypowered.api.proxy.server.ServerInfo;
import de.fel1x.teamcrimx.cloud.protocol.ClientKind;
import de.fel1x.teamcrimx.cloud.protocol.CloudEnvironment;
import de.fel1x.teamcrimx.cloud.protocol.Packet;
import de.fel1x.teamcrimx.cloud.protocol.PlayerSnapshot;
import de.fel1x.teamcrimx.cloud.protocol.ServerLifecycle;
import de.fel1x.teamcrimx.cloud.protocol.ServerSnapshot;
import de.fel1x.teamcrimx.cloud.protocol.ServerState;
import de.fel1x.teamcrimx.cloud.protocol.client.CloudClient;
import de.fel1x.teamcrimx.cloud.proxy.command.CloudCommand;
import de.fel1x.teamcrimx.cloud.proxy.command.ForwardCommand;
import de.fel1x.teamcrimx.cloud.proxy.command.LobbyCommand;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Velocity plugin of CrimxCloud. Connects to the hub of the controller, registers every server it
 * reports, sends players to the emptiest lobby, reports joins, switches and quits, shows the
 * network-wide tab header/footer and handles maintenance.
 */
@Plugin(id = "crimxproxy", name = "CrimxProxy", version = "3.0.0", authors = "teamcrimx",
        description = "Proxy part of the CrimxCloud network")
public final class CrimxProxy {

    /** Players with it may join during maintenance */
    public static final String BYPASS_PERMISSION = "crimxcloud.maintenance.bypass";

    private final ProxyServer proxy;
    private final Logger logger;
    private final Path dataDirectory;
    private final Map<String, ServerSnapshot> servers = new ConcurrentHashMap<>();
    private final Map<UUID, PlayerSnapshot> players = new ConcurrentHashMap<>();
    private final Map<UUID, Long> joinedAt = new ConcurrentHashMap<>();
    private final Map<Long, CompletableFuture<List<String>>> completions = new ConcurrentHashMap<>();
    private final AtomicLong requestIds = new AtomicLong();
    private final Set<String> registered = ConcurrentHashMap.newKeySet();

    private volatile boolean maintenance;
    private volatile Set<String> maintenanceTasks = Set.of();
    private volatile boolean welcomed;
    private ProxyConfig config;
    private String name;
    private @Nullable CloudClient client;

    @Inject
    public CrimxProxy(ProxyServer proxy, Logger logger, @DataDirectory Path dataDirectory) {
        this.proxy = proxy;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onInitialize(ProxyInitializeEvent event) {
        try {
            this.config = ProxyConfig.load(this.dataDirectory);
        } catch (IOException exception) {
            this.logger.error("config.yml could not be read", exception);
            return;
        }
        if (!CloudEnvironment.isPresent()) {
            this.logger.error("Not started by CrimxCloud ({} missing) - CrimxProxy stays inactive", CloudEnvironment.ENV_HUB);
            return;
        }
        CloudEnvironment environment = CloudEnvironment.load();
        this.name = environment.descriptor().name();

        // servers from velocity.toml are not part of the network
        for (RegisteredServer server : List.copyOf(this.proxy.getAllServers())) {
            this.proxy.unregisterServer(server.getServerInfo());
        }

        this.proxy.getEventManager().register(this, new ConnectionListener(this));
        var commands = this.proxy.getCommandManager();
        commands.register(commands.metaBuilder("cloud").aliases("crimxcloud").plugin(this).build(), new CloudCommand(this));
        commands.register(commands.metaBuilder("hub").aliases("lobby", "l").plugin(this).build(), new LobbyCommand(this));
        commands.register(commands.metaBuilder("find").plugin(this).build(), new ForwardCommand(this, "player", "crimxcloud.find"));
        commands.register(commands.metaBuilder("alert").plugin(this).build(), new ForwardCommand(this, "alert", "crimxcloud.alert"));
        commands.register(commands.metaBuilder("maintenance").aliases("wartung").plugin(this).build(),
                new ForwardCommand(this, "maintenance", "crimxcloud.maintenance"));

        this.client = new CloudClient(environment.hub(), environment.token(), this::hello, this::handle,
                java.util.logging.Logger.getLogger("CrimxProxy"));
        this.client.start();
        this.proxy.getScheduler().buildTask(this, this::updateTabLists).repeat(Duration.ofSeconds(1)).schedule();
        this.logger.info("CrimxProxy started as {}", this.name);
    }

    @Subscribe
    public void onShutdown(ProxyShutdownEvent event) {
        if (this.client != null) {
            this.client.close();
        }
    }

    // ---------------------------------------------------------------- hub

    private Packet.Hello hello() {
        List<PlayerSnapshot> online = new ArrayList<>();
        for (Player player : this.proxy.getAllPlayers()) {
            String server = player.getCurrentServer().map(connection -> connection.getServerInfo().getName()).orElse(null);
            online.add(new PlayerSnapshot(player.getUniqueId(), player.getUsername(), this.name, server, null,
                    this.joinedAt.getOrDefault(player.getUniqueId(), System.currentTimeMillis())));
        }
        return new Packet.Hello(Packet.PROTOCOL_VERSION, ClientKind.PROXY, this.name, true, null, online);
    }

    // network thread of the client
    private void handle(Packet packet) {
        switch (packet) {
            case Packet.Welcome(List<ServerSnapshot> servers, List<PlayerSnapshot> players) -> {
                this.servers.clear();
                servers.forEach(server -> this.servers.put(key(server.name()), server));
                this.players.clear();
                players.forEach(player -> this.players.put(player.uniqueId(), player));
                this.syncRegistered();
                this.welcomed = true;
            }
            case Packet.ServerUpdate(ServerSnapshot server) -> {
                this.servers.put(key(server.name()), server);
                this.syncRegistered();
            }
            case Packet.ServerRemoved(String server) -> {
                this.servers.remove(key(server));
                this.syncRegistered();
            }
            case Packet.PlayerConnected(PlayerSnapshot player) -> this.players.put(player.uniqueId(), player);
            case Packet.PlayerDisconnected(UUID uniqueId) -> this.players.remove(uniqueId);
            case Packet.PlayerSwitched(UUID uniqueId, String server, String task) ->
                    this.players.computeIfPresent(uniqueId, (key, player) -> player.withServer(server, task));
            case Packet.ChatMessage(UUID target, String component) -> {
                Component message = GsonComponentSerializer.gson().deserialize(component);
                if (target == null) {
                    this.proxy.getAllPlayers().forEach(player -> player.sendMessage(message));
                } else {
                    this.proxy.getPlayer(target).ifPresent(player -> player.sendMessage(message));
                }
            }
            case Packet.Connect(UUID uniqueId, String server) -> this.proxy.getPlayer(uniqueId).ifPresent(player -> {
                Optional<RegisteredServer> target = server != null ? this.proxy.getServer(server) : this.findLobby(player, null);
                target.ifPresent(registered -> player.createConnectionRequest(registered).fireAndForget());
            });
            case Packet.Kick(UUID uniqueId, String component) -> this.proxy.getPlayer(uniqueId)
                    .ifPresent(player -> player.disconnect(GsonComponentSerializer.gson().deserialize(component)));
            case Packet.CommandOutput(UUID target, String line) ->
                    this.proxy.getPlayer(target).ifPresent(player -> player.sendMessage(Texts.cloud(line)));
            case Packet.CompleteResult(long requestId, List<String> candidates) -> {
                CompletableFuture<List<String>> future = this.completions.remove(requestId);
                if (future != null) {
                    future.complete(candidates != null ? candidates : List.of());
                }
            }
            case Packet.Maintenance(boolean network, Set<String> tasks) -> this.applyMaintenance(network, tasks);
            case Packet.Rejected(String reason) -> this.logger.error("CrimxCloud rejected this proxy: {}", reason);
            default -> {
                // packets for game servers
            }
        }
    }

    // registers servers once they start and removes them when they are gone
    private synchronized void syncRegistered() {
        Set<String> wanted = new HashSet<>();
        for (ServerSnapshot server : this.servers.values()) {
            if (server.kind() == ClientKind.SERVER && server.lifecycle() != ServerLifecycle.PREPARED) {
                wanted.add(server.name());
                if (this.registered.add(server.name())) {
                    this.proxy.registerServer(new ServerInfo(server.name(), new InetSocketAddress(server.host(), server.port())));
                }
            }
        }
        for (String server : List.copyOf(this.registered)) {
            if (!wanted.contains(server)) {
                this.registered.remove(server);
                this.proxy.getServer(server).ifPresent(registered -> this.proxy.unregisterServer(registered.getServerInfo()));
            }
        }
    }

    private void applyMaintenance(boolean network, @Nullable Set<String> tasks) {
        boolean enabled = network && !this.maintenance;
        this.maintenance = network;
        Set<String> lower = new HashSet<>();
        if (tasks != null) {
            tasks.forEach(task -> lower.add(key(task)));
        }
        this.maintenanceTasks = Set.copyOf(lower);
        if (enabled) {
            Component reason = ProxyConfig.render(this.config.maintenance());
            for (Player player : this.proxy.getAllPlayers()) {
                if (!player.hasPermission(BYPASS_PERMISSION)) {
                    player.disconnect(reason);
                }
            }
        }
    }

    /** Sends a command line to the controller as the player */
    public boolean runCommand(Player player, String line) {
        CloudClient current = this.client;
        return current != null && current.send(new Packet.CommandRequest(player.getUniqueId(), player.getUsername(), line));
    }

    /** @return completions of the controller for the line, empty after a short timeout */
    public CompletableFuture<List<String>> complete(String line) {
        CloudClient current = this.client;
        long requestId = this.requestIds.incrementAndGet();
        CompletableFuture<List<String>> future = new CompletableFuture<>();
        this.completions.put(requestId, future);
        if (current == null || !current.send(new Packet.CompleteRequest(requestId, line))) {
            this.completions.remove(requestId);
            return CompletableFuture.completedFuture(List.of());
        }
        return future.completeOnTimeout(List.of(), 2, TimeUnit.SECONDS)
                .whenComplete((result, error) -> this.completions.remove(requestId));
    }

    /** Reports a player event to the hub */
    void report(Packet packet) {
        CloudClient current = this.client;
        if (current != null) {
            current.send(packet);
        }
    }

    // ---------------------------------------------------------------- lobbies

    /**
     * @param exclude server the player just left or was kicked from
     * @return the emptiest running lobby the player may join
     */
    public Optional<RegisteredServer> findLobby(Player player, @Nullable String exclude) {
        boolean bypass = player.hasPermission(BYPASS_PERMISSION);
        return this.servers.values().stream()
                .filter(server -> server.kind() == ClientKind.SERVER && server.lobby())
                .filter(server -> server.lifecycle() == ServerLifecycle.ONLINE)
                .filter(server -> exclude == null || !server.name().equalsIgnoreCase(exclude))
                .filter(server -> bypass || !this.isInMaintenance(server.task()))
                .filter(server -> {
                    ServerState state = server.state();
                    return state == null || state.maxPlayers() <= 0 || server.onlineCount() < state.maxPlayers();
                })
                .min(Comparator.comparingInt(ServerSnapshot::onlineCount))
                .flatMap(server -> this.proxy.getServer(server.name()));
    }

    public boolean isLobby(String serverName) {
        ServerSnapshot server = this.servers.get(key(serverName));
        return server != null && server.lobby();
    }

    // ---------------------------------------------------------------- tab list

    private void updateTabLists() {
        if (this.config == null) {
            return;
        }
        String online = String.valueOf(this.networkPlayerCount());
        String max = String.valueOf(this.config.maxPlayers());
        for (Player player : this.proxy.getAllPlayers()) {
            String server = player.getCurrentServer().map(connection -> connection.getServerInfo().getName()).orElse("-");
            var placeholders = new net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[]{
                    Placeholder.unparsed("online", online), Placeholder.unparsed("max", max),
                    Placeholder.unparsed("server", server), Placeholder.unparsed("ping", String.valueOf(player.getPing()))};
            player.sendPlayerListHeaderAndFooter(ProxyConfig.render(this.config.tabHeader(), placeholders),
                    ProxyConfig.render(this.config.tabFooter(), placeholders));
        }
    }

    // ---------------------------------------------------------------- state

    /** @return players of the whole network, this proxy only while not connected to the hub */
    public int networkPlayerCount() {
        return this.welcomed ? this.players.size() : this.proxy.getPlayerCount();
    }

    public boolean isMaintenance() {
        return this.maintenance;
    }

    public boolean isInMaintenance(@Nullable String task) {
        return task != null && this.maintenanceTasks.contains(key(task));
    }

    public @Nullable String taskOf(String serverName) {
        ServerSnapshot server = this.servers.get(key(serverName));
        return server != null ? server.task() : null;
    }

    public boolean isWelcomed() {
        return this.welcomed;
    }

    public ProxyServer proxy() {
        return this.proxy;
    }

    public ProxyConfig config() {
        return this.config;
    }

    String name() {
        return this.name;
    }

    Map<UUID, Long> joinedAt() {
        return this.joinedAt;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
