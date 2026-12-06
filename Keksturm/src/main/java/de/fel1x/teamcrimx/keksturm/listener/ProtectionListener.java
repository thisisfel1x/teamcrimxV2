package de.fel1x.teamcrimx.keksturm.listener;

import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.item.SpecialItem;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.weather.WeatherChangeEvent;

/**
 * Nothing changes in the waiting lobby and after the round; hunger is off, the map does not change
 * by itself.
 */
public class ProtectionListener implements Listener {

    private final Keksturm plugin;

    public ProtectionListener(Keksturm plugin) {
        this.plugin = plugin;
    }

    private boolean isPlaying(Player player) {
        KtMatch match = this.plugin.getMatch(player);
        return match != null && match.getGamestate() == Gamestate.INGAME && match.getGame().isPlaying(player);
    }

    // no hunger in Keksturm: cookies are money, not food
    @EventHandler(priority = EventPriority.LOW)
    public void on(FoodLevelChangeEvent event) {
        event.setCancelled(true);
        if (event.getEntity() instanceof Player player) {
            player.setFoodLevel(20);
            player.setSaturation(20);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(PlayerItemConsumeEvent event) {
        if (!this.isPlaying(event.getPlayer())) {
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
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != player.getInventory()) {
            return;
        }
        KtMatch match = this.plugin.getMatch(player);
        if (match == null || match.getGamestate().isLobbyPhase() || match.getGamestate() == Gamestate.PREPARING) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(CraftItemEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void on(LeavesDecayEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void on(BlockBurnEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void on(BlockFadeEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void on(BlockFormEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void on(BlockSpreadEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void on(BlockGrowEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void on(EntityChangeBlockEvent event) {
        if (!(event.getEntity() instanceof org.bukkit.entity.FallingBlock)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void on(WeatherChangeEvent event) {
        if (event.toWeatherState()) {
            event.setCancelled(true);
        }
    }

    // vanilla drops in the lobby (e.g. from item frames) are not wanted - only items on the map of a round
    @EventHandler
    public void on(ItemSpawnEvent event) {
        KtMatch match = this.plugin.getMatch(event.getEntity().getWorld());
        if (match == null || match.getGameOrNull() == null || event.getEntity().getWorld() != match.getGame().getWorld()) {
            event.setCancelled(true);
            return;
        }
        // the star and the tower teleport never lie around
        SpecialItem special = SpecialItem.of(event.getEntity().getItemStack());
        if (special == SpecialItem.PROGRESS || special == SpecialItem.TOWER_TELEPORT) {
            event.setCancelled(true);
        }
    }
}
