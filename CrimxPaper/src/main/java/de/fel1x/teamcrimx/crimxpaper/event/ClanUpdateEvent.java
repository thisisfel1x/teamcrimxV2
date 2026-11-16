package de.fel1x.teamcrimx.crimxpaper.event;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Called on the main thread after a player on this server created, joined or left a clan.
 */
public class ClanUpdateEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    public ClanUpdateEvent(Player player) {
        super(player);
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }
}
