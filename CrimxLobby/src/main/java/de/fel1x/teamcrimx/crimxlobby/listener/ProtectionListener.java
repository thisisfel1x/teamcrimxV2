package de.fel1x.teamcrimx.crimxlobby.listener;

import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.weather.WeatherChangeEvent;

/**
 * Keeps the lobby world untouched: nothing can be changed unless the player is in build mode.
 */
public class ProtectionListener implements Listener {

    private final CrimxLobby plugin;

    public ProtectionListener(CrimxLobby plugin) {
        this.plugin = plugin;
    }

    private void cancelUnlessBuilding(Cancellable event, Player player) {
        if (!this.plugin.getPlayers().isBuilding(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void on(BlockBreakEvent event) {
        this.cancelUnlessBuilding(event, event.getPlayer());
    }

    @EventHandler
    public void on(BlockPlaceEvent event) {
        this.cancelUnlessBuilding(event, event.getPlayer());
    }

    @EventHandler
    public void on(PlayerBucketEmptyEvent event) {
        this.cancelUnlessBuilding(event, event.getPlayer());
    }

    @EventHandler
    public void on(PlayerDropItemEvent event) {
        this.cancelUnlessBuilding(event, event.getPlayer());
    }

    @EventHandler
    public void on(PlayerSwapHandItemsEvent event) {
        this.cancelUnlessBuilding(event, event.getPlayer());
    }

    @EventHandler
    public void on(PlayerArmorStandManipulateEvent event) {
        this.cancelUnlessBuilding(event, event.getPlayer());
    }

    @EventHandler
    public void on(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            this.cancelUnlessBuilding(event, player);
        }
    }

    @EventHandler
    public void on(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            this.cancelUnlessBuilding(event, player);
        }
    }

    // trampling farmland
    @EventHandler
    public void on(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL && event.getClickedBlock() != null
                && event.getClickedBlock().getType() == Material.FARMLAND) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void on(EntityDamageEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void on(FoodLevelChangeEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void on(WeatherChangeEvent event) {
        if (event.toWeatherState()) {
            event.setCancelled(true);
        }
    }
}
