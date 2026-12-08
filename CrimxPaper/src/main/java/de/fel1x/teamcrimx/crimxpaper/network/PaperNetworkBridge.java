package de.fel1x.teamcrimx.crimxpaper.network;

import de.fel1x.teamcrimx.crimxapi.network.NetworkBridge;
import de.fel1x.teamcrimx.crimxapi.network.NetworkListener;
import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;
import de.fel1x.teamcrimx.crimxapi.network.cloud.CrimxCloudBridge;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.rank.RankService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * The network bridge of a Paper server: the bridge of CrimxCloud with shortcuts for players who
 * are on this server - messages are delivered directly and names carry the rank prefix from
 * LuckPerms.
 */
public class PaperNetworkBridge implements NetworkBridge {

    private final CrimxCloudBridge cloud;

    private PaperNetworkBridge(CrimxCloudBridge cloud) {
        this.cloud = cloud;
    }

    /**
     * Connects to the controller that started this server.
     *
     * @throws IllegalStateException if the server was not started by CrimxCloud
     */
    public static PaperNetworkBridge create(Logger logger) {
        if (!CrimxCloudBridge.isAvailable()) {
            throw new IllegalStateException("This server was not started by CrimxCloud (environment and crimx-cloud.json missing)");
        }
        return new PaperNetworkBridge(new CrimxCloudBridge(logger));
    }

    /** The server stops by itself; tells the controller and disconnects */
    public void close() {
        this.cloud.close();
    }

    /** Called on the first tick: the server has started and accepts players */
    public void markReady() {
        this.cloud.markReady(net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(Bukkit.motd()), Bukkit.getMaxPlayers());
    }

    /** @return {@code true} if the task of this server is a lobby ({@code lobby: true}) */
    public boolean isLobby() {
        return this.cloud.isLobby();
    }

    // ---------------------------------------------------------------- shortcuts

    @Override
    public void sendMessage(UUID uniqueId, Component message) {
        Player player = Bukkit.getPlayer(uniqueId);
        if (player != null) {
            player.sendMessage(message);
            return;
        }
        this.cloud.sendMessage(uniqueId, message);
    }

    @Override
    public Component getDisplayName(UUID uniqueId) {
        String name = this.getName(uniqueId);
        RankService ranks = CrimxPaper.getInstance().getRankService();
        if (ranks == null || name == null) {
            return this.cloud.getDisplayName(uniqueId);
        }
        return ranks.getDisplayName(uniqueId, name);
    }

    // ---------------------------------------------------------------- delegated

    @Override
    public boolean isOnline(UUID uniqueId) {
        return this.cloud.isOnline(uniqueId);
    }

    @Override
    public @Nullable String getName(UUID uniqueId) {
        return this.cloud.getName(uniqueId);
    }

    @Override
    public @Nullable UUID getUniqueId(String name) {
        return this.cloud.getUniqueId(name);
    }

    @Override
    public @Nullable String getServerName(UUID uniqueId) {
        return this.cloud.getServerName(uniqueId);
    }

    @Override
    public @Nullable String getTaskName(UUID uniqueId) {
        return this.cloud.getTaskName(uniqueId);
    }

    @Override
    public void broadcastMessage(Component message) {
        this.cloud.broadcastMessage(message);
    }

    @Override
    public void connect(UUID uniqueId, String serverName) {
        this.cloud.connect(uniqueId, serverName);
    }

    @Override
    public void connectToFallback(UUID uniqueId) {
        this.cloud.connectToFallback(uniqueId);
    }

    @Override
    public String getCurrentServerName() {
        return this.cloud.getCurrentServerName();
    }

    @Override
    public String getCurrentTaskName() {
        return this.cloud.getCurrentTaskName();
    }

    @Override
    public List<ServerInfo> getServers() {
        return this.cloud.getServers();
    }

    @Override
    public @Nullable String startServer(String taskName, Map<String, Object> properties) {
        return this.cloud.startServer(taskName, properties);
    }

    @Override
    public void startPreparedServer(String serverName) {
        this.cloud.startPreparedServer(serverName);
    }

    @Override
    public Map<String, Object> getStartProperties() {
        return this.cloud.getStartProperties();
    }

    @Override
    public void publishServerState(String motd, int maxPlayers, boolean joinable, Map<String, Object> properties) {
        this.cloud.publishServerState(motd, maxPlayers, joinable, properties);
    }

    @Override
    public boolean isJoinable() {
        return this.cloud.isJoinable();
    }

    @Override
    public void sendServerMessage(String serverName, String channel, Map<String, String> payload) {
        this.cloud.sendServerMessage(serverName, channel, payload);
    }

    @Override
    public void addServerMessageListener(String channel, Consumer<Map<String, String>> listener) {
        this.cloud.addServerMessageListener(channel, listener);
    }

    @Override
    public void addListener(NetworkListener listener) {
        this.cloud.addListener(listener);
    }

    @Override
    public void removeListener(NetworkListener listener) {
        this.cloud.removeListener(listener);
    }
}
