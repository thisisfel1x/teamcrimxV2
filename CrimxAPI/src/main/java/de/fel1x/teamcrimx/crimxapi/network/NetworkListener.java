package de.fel1x.teamcrimx.crimxapi.network;

import java.util.UUID;

/**
 * Network wide player events. They are delivered to every server of the network and may be
 * called from any thread.
 */
public interface NetworkListener {

    /** A player connected to the network. */
    default void onNetworkJoin(UUID uniqueId) {
    }

    /** A player left the network. */
    default void onNetworkQuit(UUID uniqueId) {
    }

    /**
     * A player moved to another server.
     *
     * @param serverName name of the server the player is on now
     * @param taskName   task of that server
     */
    default void onServerSwitch(UUID uniqueId, String serverName, String taskName) {
    }
}
