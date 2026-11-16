package de.fel1x.teamcrimx.crimxpaper.cosmetic;

import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;

import java.util.Random;

/**
 * A cosmetic which is active for exactly one player. Instances are created by the
 * {@link CosmeticRegistry} when a player selects the cosmetic and are discarded when it stops.
 * <p>
 * The registry also keeps one instance without a player as descriptor (name, price, icon),
 * so constructors must not touch {@link #player}.
 */
public abstract class BaseCosmetic extends InventoryCosmetic implements Listener {

    protected final Player player;
    protected final CrimxPaper plugin;
    protected final Random random = new Random();

    private boolean scheduled;

    public BaseCosmetic(Player player, CrimxPaper plugin) {
        this.player = player;
        this.plugin = plugin;
    }

    public void startCosmetic(Player player) {
        this.plugin.getServer().getPluginManager().registerEvents(this, this.plugin);
    }

    public void stopCosmetic(Player player) {
        HandlerList.unregisterAll(this);
        if (this.scheduled && !this.isCancelled()) {
            this.cancel();
        }
    }

    /**
     * Runs {@link #run()} repeatedly until the cosmetic stops.
     */
    protected void startTimer(long delay, long period) {
        this.scheduled = true;
        this.runTaskTimer(this.plugin, delay, period);
    }

    public Player getPlayer() {
        return this.player;
    }
}
