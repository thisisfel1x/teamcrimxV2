package de.fel1x.teamcrimx.bedwars.listener;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.weather.WeatherChangeEvent;

/**
 * Nothing changes in the waiting lobby and after the round; only living players take part.
 */
public class ProtectionListener implements Listener {

    private final BedWars bedWars;

    public ProtectionListener(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    private boolean isPlaying(Player player) {
        return this.bedWars.getGamestate() == Gamestate.INGAME && this.bedWars.getGame().isAlive(player);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && !this.isPlaying(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(PlayerDropItemEvent event) {
        if (!this.isPlaying(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && !this.isPlaying(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(PlayerSwapHandItemsEvent event) {
        if (!this.isPlaying(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player && this.bedWars.getGamestate().isLobbyPhase()
                && event.getClickedInventory() == player.getInventory()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void on(LeavesDecayEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void on(WeatherChangeEvent event) {
        if (event.toWeatherState()) {
            event.setCancelled(true);
        }
    }

    // vanilla drops in the lobby (e.g. from item frames) are not wanted
    @EventHandler
    public void on(ItemSpawnEvent event) {
        if (this.bedWars.getGamestate().isLobbyPhase() && event.getEntity().getWorld() != this.bedWars.getGame().getWorld()) {
            event.setCancelled(true);
        }
    }
}
