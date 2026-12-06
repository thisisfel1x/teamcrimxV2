package de.fel1x.teamcrimx.forceitembattle.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.FibPlayer;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import de.fel1x.teamcrimx.forceitembattle.settings.Setting;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

/**
 * Players may only change the world and their inventory while they play a running round. Damage and hunger
 * follow the settings of the round.
 */
public class ProtectionListener implements Listener {

    private final ForceItemBattle plugin;

    public ProtectionListener(ForceItemBattle plugin) {
        this.plugin = plugin;
    }

    private boolean canAct(Player player) {
        return this.plugin.isInSetup()
                || (this.plugin.getGamestate() == Gamestate.INGAME && this.plugin.getGame().isPlaying(player));
    }

    private void protect(Cancellable event, Player player) {
        if (!this.canAct(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(BlockBreakEvent event) {
        this.protect(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(BlockPlaceEvent event) {
        this.protect(event, event.getPlayer());
    }

    @EventHandler
    public void on(PlayerBucketFillEvent event) {
        this.protect(event, event.getPlayer());
    }

    @EventHandler
    public void on(PlayerBucketEmptyEvent event) {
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
    public void on(PlayerSwapHandItemsEvent event) {
        this.protect(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            this.protect(event, player);
        }
    }

    @EventHandler
    public void on(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            this.protect(event, player);
        }
    }

    @EventHandler
    public void on(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player) {
            this.protect(event, player);
        }
    }

    // exhaustion drains saturation and then the food bar - without it the bar stays full
    @EventHandler
    public void on(EntityExhaustionEvent event) {
        if (event.getEntity() instanceof Player player
                && (!this.canAct(player) || this.plugin.getSettings().isEnabled(Setting.NO_HUNGER))) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void on(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!this.canAct(player)) {
            event.setCancelled(true);
        } else if (this.plugin.getSettings().isEnabled(Setting.NO_DAMAGE)
                // the void and /kill still kill - otherwise a player would fall forever
                && event.getCause() != EntityDamageEvent.DamageCause.VOID
                && event.getCause() != EntityDamageEvent.DamageCause.KILL) {
            event.setCancelled(true);
        }
    }

    // players outside of the round (waiting lobby, results) do not hurt anything
    @EventHandler
    public void on(EntityDamageByEntityEvent event) {
        Player damager = event.getDamager() instanceof Player player ? player
                : event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter ? shooter
                : null;
        if (damager != null && !this.canAct(damager)) {
            event.setCancelled(true);
        }
    }

    // frozen on the spawn until the round starts - looking around is allowed
    @EventHandler(ignoreCancelled = true)
    public void on(PlayerMoveEvent event) {
        if (this.plugin.getGamestate() == Gamestate.PREGAME && event.hasChangedPosition()
                && this.plugin.getGame().isPlaying(event.getPlayer())) {
            Location to = event.getFrom().clone();
            to.setYaw(event.getTo().getYaw());
            to.setPitch(event.getTo().getPitch());
            event.setTo(to);
        }
    }

    // the inventory is kept by the game rule; the item above the head falls off and is shown again on respawn
    @EventHandler
    public void on(PlayerDeathEvent event) {
        Player player = event.getEntity();
        FibPlayer fibPlayer = this.plugin.getGame().get(player);
        if (this.plugin.getGamestate() == Gamestate.INGAME && fibPlayer != null && !fibPlayer.isSpectator()) {
            fibPlayer.removeItem();
            event.deathMessage(Messages.info(Prefix.FORCE_ITEM_BATTLE, player.displayName(), " ist gestorben"));
        } else {
            event.deathMessage(null);
        }
    }

    @EventHandler
    public void on(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (this.plugin.getGamestate().isRunning()) {
            if (!event.isBedSpawn() && !event.isAnchorSpawn()) {
                event.setRespawnLocation(this.plugin.getGameSpawn());
            }
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> this.showItem(player));
        } else if (this.plugin.getWaitingLobby().getSpawn() != null) {
            event.setRespawnLocation(this.plugin.getWaitingLobby().getSpawn());
        }
    }

    // passengers do not travel through portals
    @EventHandler
    public void on(PlayerChangedWorldEvent event) {
        this.showItem(event.getPlayer());
    }

    private void showItem(Player player) {
        FibPlayer fibPlayer = this.plugin.getGame().get(player);
        if (player.isOnline() && this.plugin.getGamestate() == Gamestate.INGAME && fibPlayer != null
                && !fibPlayer.isSpectator() && fibPlayer.getTeam() != null) {
            fibPlayer.showItem(fibPlayer.getTeam().getCurrentItem());
        }
    }
}
