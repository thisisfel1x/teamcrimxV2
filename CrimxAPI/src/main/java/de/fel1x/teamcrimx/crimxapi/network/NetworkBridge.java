package de.fel1x.teamcrimx.crimxapi.network;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Everything the API needs to know about the network (who is online, where, how to reach them).
 * Keeps the services independent of the cloud system and of the server software.
 */
public interface NetworkBridge {

    boolean isOnline(UUID uniqueId);

    /**
     * @return the last known name of a player who has been on the network before
     */
    @Nullable String getName(UUID uniqueId);

    /**
     * @return the unique id of a player who has been on the network before
     */
    @Nullable UUID getUniqueId(String name);

    /**
     * @return name of the service the player is connected to (e.g. {@code MlgWars-2}) or {@code null} if offline
     */
    @Nullable String getServerName(UUID uniqueId);

    /**
     * @return task of the service the player is connected to (e.g. {@code MlgWars}) or {@code null} if offline
     */
    @Nullable String getTaskName(UUID uniqueId);

    /**
     * Sends a chat message to a player on any server of the network. No-op if the player is offline.
     */
    void sendMessage(UUID uniqueId, Component message);

    void broadcastMessage(Component message);

    /**
     * Sends the player to another service.
     */
    void connect(UUID uniqueId, String serverName);

    /**
     * Sends the player to a lobby / fallback server chosen by the proxy.
     */
    void connectToFallback(UUID uniqueId);

    /**
     * @return the name of the player as it should be shown in messages
     */
    Component getDisplayName(UUID uniqueId);

    String getCurrentServerName();

    String getCurrentTaskName();

    // ---------------------------------------------------------------- servers

    /**
     * @return all servers of the network. This is a request to the cloud - never call it on the main thread
     */
    List<ServerInfo> getServers();

    /**
     * Creates and starts a new server of a task.
     *
     * @param properties values the new server can read on startup through {@link #getStartProperties()}
     * @return the name of the new server, {@code null} if the task does not exist or the cloud refused to create it
     */
    @Nullable String startServer(String taskName, Map<String, Object> properties);

    /**
     * Starts a server which was created but never started ({@link ServerInfo#prepared()}).
     */
    void startPreparedServer(String serverName);

    /**
     * @return the properties this server was requested with, empty if it was started by the cloud itself
     */
    Map<String, Object> getStartProperties();

    /**
     * Publishes the state of this server to the network.
     *
     * @param motd       short description, e.g. the map
     * @param maxPlayers slots of the server
     * @param joinable   {@code false} marks the server as "in game": nobody is sent to it anymore
     * @param properties custom values other servers can read from {@link ServerInfo#properties()}
     */
    void publishServerState(String motd, int maxPlayers, boolean joinable, Map<String, Object> properties);

    /** @return what this server last published as {@code joinable}, {@code false} before the first publish */
    boolean isJoinable();

    // ---------------------------------------------------------------- server messages

    /**
     * Sends a short message to the plugins of one server ({@link #addServerMessageListener}).
     * Delivery is best effort: whatever must not get lost is written to the database first.
     */
    void sendServerMessage(String serverName, String channel, Map<String, String> payload);

    /**
     * Listens to server messages of a channel. The listener runs on a network thread.
     */
    void addServerMessageListener(String channel, Consumer<Map<String, String>> listener);

    void addListener(NetworkListener listener);

    void removeListener(NetworkListener listener);
}
