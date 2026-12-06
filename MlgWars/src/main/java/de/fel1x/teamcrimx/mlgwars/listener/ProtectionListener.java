package de.fel1x.teamcrimx.mlgwars.listener;

import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerEggThrowEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.weather.WeatherChangeEvent;

/**
 * Players may only change the world and their inventory while they are alive in a running round.
 */
public class ProtectionListener implements Listener {

    private static final int OFF_HAND_RAW_SLOT = 45;

    private final MlgWars mlgWars;

    public ProtectionListener(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    private boolean canAct(Player player) {
        MlgWarsMatch match = this.mlgWars.getMatch(player);
        if (match == null) {
            return false;
        }
        Gamestate gamestate = match.getGamestateHandler().getGamestate();
        return (gamestate == Gamestate.PREGAME || gamestate == Gamestate.INGAME) && match.getData().getPlayers().contains(player);
    }

    private void protect(Cancellable event, Player player) {
        if (!this.canAct(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void on(BlockBreakEvent event) {
        this.protect(event, event.getPlayer());
    }

    @EventHandler
    public void on(BlockPlaceEvent event) {
        this.protect(event, event.getPlayer());
    }

    @EventHandler
    public void on(PlayerDropItemEvent event) {
        this.protect(event, event.getPlayer());
    }

    @EventHandler
    public void on(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            this.protect(event, player);
        }
    }

    @EventHandler
    public void on(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player) {
            this.protect(event, player);
        }
    }

    @EventHandler
    public void on(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        // the off hand is not part of the game
        if (event.getRawSlot() == OFF_HAND_RAW_SLOT) {
            event.setCancelled(true);
            return;
        }
        this.protect(event, player);
    }

    @EventHandler
    public void on(PlayerSwapHandItemsEvent event) {
        event.setCancelled(true);
    }

    // spectators are invisible - mobs must not give them away
    @EventHandler
    public void on(EntityTargetEvent event) {
        if (event.getTarget() instanceof Player player) {
            MlgWarsMatch match = this.mlgWars.getMatch(player);
            if (match == null || match.getData().getSpectators().contains(player)) {
                event.setCancelled(true);
            }
        }
    }

    // gliding only starts from the ground (kits launch players themselves)
    @EventHandler
    public void on(EntityToggleGlideEvent event) {
        if (event.isGliding() && !event.getEntity().isOnGround()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void on(PlayerEggThrowEvent event) {
        event.setHatching(false);
    }

    @EventHandler
    public void on(WeatherChangeEvent event) {
        if (event.toWeatherState()) {
            event.setCancelled(true);
        }
    }
}
