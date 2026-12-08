package de.fel1x.teamcrimx.crimxpaper.network;

import de.fel1x.teamcrimx.crimxapi.network.CloudNetBridge;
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
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * The network bridge of a Paper server: the bridge of the cloud (CloudNet or CrimxCloud) with
 * shortcuts for players who are on this server - messages are delivered directly and names carry
 * the rank prefix from LuckPerms.
 */
public class PaperNetworkBridge implements NetworkBridge {

    private final NetworkBridge cloud;
    private final Runnable closer;

    private PaperNetworkBridge(NetworkBridge cloud, Runnable closer) {
        this.cloud = cloud;
        this.closer = closer;
    }

    /**
     * Picks the bridge of the cloud this server runs in.
     *
     * @param setting {@code auto} (CrimxCloud if it started this process, otherwise CloudNet),
     *                {@code crimx} or {@code cloudnet}
     */
    public static PaperNetworkBridge create(String setting, Logger logger) {
        boolean crimx = switch (setting.toLowerCase(Locale.ROOT)) {
            case "crimx" -> true;
            case "cloudnet" -> false;
            default -> CrimxCloudBridge.isAvailable();
        };
        logger.info("Network bridge: " + (crimx ? "CrimxCloud" : "CloudNet"));
        return crimx ? crimxCloud(logger) : cloudNet();
    }

    private static PaperNetworkBridge crimxCloud(Logger logger) {
        CrimxCloudBridge bridge = new CrimxCloudBridge(logger);
        return new PaperNetworkBridge(bridge, bridge::close);
    }

    // own method: the CloudNet classes are only touched when CloudNet is used
    private static PaperNetworkBridge cloudNet() {
        CloudNetBridge bridge = new CloudNetBridge();
        return new PaperNetworkBridge(bridge, bridge::close);
    }

    /** Disconnects from the cloud */
    public void close() {
        this.closer.run();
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
