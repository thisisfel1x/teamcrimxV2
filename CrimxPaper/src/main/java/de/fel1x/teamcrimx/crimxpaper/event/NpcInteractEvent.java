package de.fel1x.teamcrimx.crimxpaper.event;

import de.fel1x.teamcrimx.crimxpaper.npc.Npc;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Called on the main thread when a player clicks an {@link Npc} with the main hand.
 */
public class NpcInteractEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Npc npc;
    private final Click click;

    public NpcInteractEvent(Player player, Npc npc, Click click) {
        super(player);
        this.npc = npc;
        this.click = click;
    }

    public Npc getNpc() {
        return this.npc;
    }

    public Click getClick() {
        return this.click;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    /** Left click (attack) or right click (interact) */
    public enum Click {
        LEFT,
        RIGHT
    }
}
