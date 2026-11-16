package de.fel1x.teamcrimx.crimxpaper.event;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Called on the main thread after the balance of an online player changed on this server.
 */
public class PlayerCoinsChangeEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final int newCoins;

    public PlayerCoinsChangeEvent(Player player, int newCoins) {
        super(player);
        this.newCoins = newCoins;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    public int getNewCoins() {
        return this.newCoins;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }
}
