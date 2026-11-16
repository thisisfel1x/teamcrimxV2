package de.fel1x.teamcrimx.crimxpaper.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Called on the main thread of every server when a player joins or leaves the network.
 * Useful to refresh friend related displays (scoreboards, inventories).
 */
public class FriendStatusEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID uniqueId;
    private final boolean online;

    public FriendStatusEvent(UUID uniqueId, boolean online) {
        this.uniqueId = uniqueId;
        this.online = online;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /**
     * @return the player who joined or left the network
     */
    public UUID getUniqueId() {
        return this.uniqueId;
    }

    public boolean isOnline() {
        return this.online;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }
}
