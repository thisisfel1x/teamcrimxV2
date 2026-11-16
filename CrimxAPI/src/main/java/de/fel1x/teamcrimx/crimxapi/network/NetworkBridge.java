package de.fel1x.teamcrimx.crimxapi.network;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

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
     * @return rank display + name (legacy formatted by the permission system) or the plain name
     */
    Component getDisplayName(UUID uniqueId);

    String getCurrentServerName();

    String getCurrentTaskName();
}
