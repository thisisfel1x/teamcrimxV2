package de.fel1x.teamcrimx.bingo.listener;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.bingo.settings.Setting;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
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
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

/**
 * Players may only change the world and their inventory while they play a running round.
 * Damage and hunger follow the settings of the round.
 */
public class ProtectionListener implements Listener {

    private final Bingo bingo;

    public ProtectionListener(Bingo bingo) {
        this.bingo = bingo;
    }

    private boolean canAct(Player player) {
        return this.bingo.isInSetup()
                || (this.bingo.getGamestate() == Gamestate.INGAME && this.bingo.getGame().isPlaying(player));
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
        if (this.bingo.getCardMaps().isCard(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            return;
        }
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
        if (!this.canAct(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    // the card stays in its slot; everything else is only locked outside a round
    @EventHandler(priority = EventPriority.LOW)
    public void on(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (this.bingo.getCardMaps().isCard(event.getCurrentItem()) || this.bingo.getCardMaps().isCard(event.getCursor())
                || (event.getHotbarButton() >= 0 && this.bingo.getCardMaps().isCard(player.getInventory().getItem(event.getHotbarButton())))) {
            event.setCancelled(true);
            return;
        }
        this.protect(event, player);
    }

    @EventHandler
    public void on(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            this.protect(event, player);
        }
    }

    @EventHandler
    public void on(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player
                && (!this.canAct(player) || !this.bingo.getSettings().isEnabled(Setting.HUNGER))) {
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
        } else if (event.getCause() == EntityDamageEvent.DamageCause.FALL && !this.bingo.getSettings().isEnabled(Setting.FALL_DAMAGE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void on(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        boolean byPlayer = event.getDamager() instanceof Player
                || (event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player);
        if (byPlayer && !this.bingo.getSettings().isEnabled(Setting.PVP)) {
            event.setCancelled(true);
        }
    }

    // frozen on the spawn until the round starts - looking around is allowed
    @EventHandler(ignoreCancelled = true)
    public void on(PlayerMoveEvent event) {
        if (this.bingo.getGamestate() == Gamestate.PREGAME && event.hasChangedPosition()
                && this.bingo.getGame().isPlaying(event.getPlayer())) {
            Location to = event.getFrom().clone();
            to.setYaw(event.getTo().getYaw());
            to.setPitch(event.getTo().getPitch());
            event.setTo(to);
        }
    }

    // players keep everything when they die - Bingo is a race, not a fight
    @EventHandler
    public void on(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (this.bingo.getGamestate() == Gamestate.INGAME && this.bingo.getGame().isPlaying(player)) {
            event.setKeepInventory(true);
            event.setKeepLevel(true);
            event.getDrops().clear();
            event.setDroppedExp(0);
            event.deathMessage(Messages.info(Prefix.BINGO, player.displayName(), " ist gestorben"));
        } else {
            event.deathMessage(null);
        }
    }

    @EventHandler
    public void on(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (this.bingo.getGamestate().isRunning() && this.bingo.getGameWorld().getWorld() != null
                && !event.isBedSpawn() && !event.isAnchorSpawn()) {
            event.setRespawnLocation(this.bingo.getGameWorld().getWorld().getSpawnLocation());
        } else if (!this.bingo.getGamestate().isRunning() && this.bingo.getWaitingLobby().getSpawn() != null) {
            event.setRespawnLocation(this.bingo.getWaitingLobby().getSpawn());
        }
    }
}
