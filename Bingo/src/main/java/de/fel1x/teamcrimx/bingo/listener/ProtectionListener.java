package de.fel1x.teamcrimx.bingo.listener;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.bingo.map.CardMaps;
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
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Players may only change the world and their inventory while they play a running round of their
 * match. Damage and hunger follow the settings of that match.
 */
public class ProtectionListener implements Listener {

    private final Bingo bingo;

    public ProtectionListener(Bingo bingo) {
        this.bingo = bingo;
    }

    private boolean canAct(Player player) {
        BingoMatch match = this.bingo.getMatch(player);
        return match != null && match.getGamestate() == Gamestate.INGAME && match.getGame().isPlaying(player);
    }

    private void protect(Cancellable event, Player player) {
        if (!this.canAct(player)) {
            event.setCancelled(true);
        }
    }

    private boolean isCard(@Nullable ItemStack item) {
        return CardMaps.isCard(this.bingo.getCardKey(), item);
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
        if (this.isCard(event.getItemDrop().getItemStack())) {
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
        this.protect(event, event.getPlayer());
    }

    // the card stays in its slot; everything else is only locked outside a round
    @EventHandler(priority = EventPriority.LOW)
    public void on(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (this.isCard(event.getCurrentItem()) || this.isCard(event.getCursor())
                || (event.getHotbarButton() >= 0 && this.isCard(player.getInventory().getItem(event.getHotbarButton())))) {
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
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        BingoMatch match = this.bingo.getMatch(player);
        if (!this.canAct(player) || match == null || !match.getSettings().isEnabled(Setting.HUNGER)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void on(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        BingoMatch match = this.bingo.getMatch(player);
        if (!this.canAct(player) || match == null) {
            event.setCancelled(true);
        } else if (event.getCause() == EntityDamageEvent.DamageCause.FALL && !match.getSettings().isEnabled(Setting.FALL_DAMAGE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void on(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        boolean byPlayer = event.getDamager() instanceof Player
                || (event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player);
        BingoMatch match = this.bingo.getMatch(player);
        if (byPlayer && (match == null || !match.getSettings().isEnabled(Setting.PVP))) {
            event.setCancelled(true);
        }
    }

    // frozen on the spawn until the round starts - looking around is allowed
    @EventHandler(ignoreCancelled = true)
    public void on(PlayerMoveEvent event) {
        if (!event.hasChangedPosition()) {
            return;
        }
        BingoMatch match = this.bingo.getMatch(event.getPlayer());
        if (match != null && match.getGamestate() == Gamestate.PREGAME && match.getGame().isPlaying(event.getPlayer())) {
            Location to = event.getFrom().clone();
            to.setYaw(event.getTo().getYaw());
            to.setPitch(event.getTo().getPitch());
            event.setTo(to);
        }
    }

    // Nether and End of the server are shared by all matches, so nobody leaves the world of their match
    @EventHandler(ignoreCancelled = true)
    public void on(PlayerPortalEvent event) {
        if (this.bingo.getMatch(event.getFrom().getWorld()) != null) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Messages.error(Prefix.BINGO, "Nether und End sind in Bingo nicht erreichbar"));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void on(EntityPortalEvent event) {
        if (this.bingo.getMatch(event.getFrom().getWorld()) != null) {
            event.setCancelled(true);
        }
    }

    // players keep everything when they die - Bingo is a race, not a fight
    @EventHandler
    public void on(PlayerDeathEvent event) {
        Player player = event.getEntity();
        BingoMatch match = this.bingo.getMatch(player);
        if (match != null && match.getGamestate() == Gamestate.INGAME && match.getGame().isPlaying(player)) {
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
        BingoMatch match = this.bingo.getMatch(event.getPlayer());
        if (match == null) {
            return;
        }
        Location respawn = match.getRespawnLocation();
        if (match.getGamestate().isRunning() && respawn != null) {
            if (!event.isBedSpawn() && !event.isAnchorSpawn()) {
                event.setRespawnLocation(respawn);
            }
        } else {
            event.setRespawnLocation(match.getLobbySpawn());
        }
    }
}
