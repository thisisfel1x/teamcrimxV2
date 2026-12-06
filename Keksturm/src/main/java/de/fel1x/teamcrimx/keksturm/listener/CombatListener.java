package de.fel1x.teamcrimx.keksturm.listener;

import de.fel1x.teamcrimx.crimxpaper.world.Region;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.SpectralArrow;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Damage, deaths and respawns. Nobody is eliminated: dead players respawn in their base and drop
 * part of the cookies they carry. There is no friendly fire.
 */
public class CombatListener implements Listener {

    private final Keksturm plugin;
    private final KtConfig config;

    public CombatListener(Keksturm plugin) {
        this.plugin = plugin;
        this.config = plugin.getKtConfig();
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        if (this.plugin.getNpcs().isNpc(entity)) {
            event.setCancelled(true);
            return;
        }
        if (!(entity instanceof Player player)) {
            return;
        }
        KtGame game = this.plugin.getGame();
        KtPlayer ktPlayer = game.get(player);
        if (this.plugin.getGamestate() != Gamestate.INGAME || ktPlayer == null || !game.isPlaying(player)) {
            event.setCancelled(true);
            // somebody fell out of the waiting lobby
            if (event.getCause() == EntityDamageEvent.DamageCause.VOID) {
                Location spawn = this.plugin.getGamestate().isLobbyPhase() ? this.plugin.getWaitingLobby().getSpawn()
                        : this.plugin.getSpectatorSpawn();
                if (spawn != null) {
                    player.teleportAsync(spawn);
                }
            }
            return;
        }
        if (ktPlayer.hasSpawnProtection()) {
            event.setCancelled(true);
            return;
        }
        // moving or getting hit stops a running teleporter
        ktPlayer.cancelTeleport();
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void on(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        KtGame game = this.plugin.getGame();
        Player attacker = this.resolveAttacker(event.getDamageSource().getCausingEntity(), event.getDamager());
        if (attacker == null || attacker == victim) {
            return;
        }
        KtTeam attackerTeam = game.getTeam(attacker);
        KtTeam victimTeam = game.getTeam(victim);
        KtPlayer victimPlayer = game.get(victim);
        if (attackerTeam == null || victimTeam == null || victimPlayer == null || attackerTeam == victimTeam) {
            event.setCancelled(true);
            return;
        }
        // the golden axe is a tool, not a weapon
        if (event.getDamager() == attacker && attacker.getInventory().getItemInMainHand().getType() == Material.GOLDEN_AXE) {
            event.setDamage(1);
        }
        if (event.getDamager() == attacker && attackerTeam.has(Upgrade.STRENGTH) && this.isInBase(game, attackerTeam, attacker.getLocation())) {
            event.setDamage(event.getDamage() * (100 + this.config.getStrengthBonusPercent()) / 100.0);
        }
        victimPlayer.recordDamage(attacker.getUniqueId());
    }

    private boolean isInBase(KtGame game, KtTeam team, Location location) {
        var spawn = team.getConfig().getSpawn();
        double radius = this.config.getBaseRadius();
        return spawn != null && location.getWorld().equals(game.getWorld())
                && game.toLocation(spawn).distanceSquared(location) <= radius * radius;
    }

    /**
     * @return the player behind a hit: the player itself, the shooter of a projectile or the igniter of TNT
     */
    private @Nullable Player resolveAttacker(@Nullable Entity causing, Entity direct) {
        for (Entity entity : new Entity[]{causing, direct}) {
            if (entity instanceof Player player) {
                return player;
            }
            if (entity instanceof TNTPrimed tnt && tnt.getSource() instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    @EventHandler(ignoreCancelled = true)
    public void on(EntityShootBowEvent event) {
        if (event.getProjectile() instanceof SpectralArrow arrow) {
            arrow.setGlowingTicks(this.config.getItemSeconds("spectral-glowing-seconds", 5) * 20);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void on(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        event.deathMessage(null);
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        if (this.plugin.getGamestate() != Gamestate.INGAME || !this.plugin.getGame().isPlaying(player)) {
            return;
        }

        // a part of the carried cookies drops, the rest is kept
        int carried = CookieItems.countCookies(player);
        int dropped = carried * this.config.getDeathDropPercent() / 100;
        if (dropped > 0) {
            CookieItems.removeCookies(player, dropped);
        }
        int drop = Math.max(1, dropped);
        Location location = player.getLocation();
        while (drop > 0) {
            int stack = Math.min(64, drop);
            player.getWorld().dropItemNaturally(location, CookieItems.cookie(stack));
            drop -= stack;
        }

        KtPlayer ktPlayer = this.plugin.getGame().get(player);
        Player killer = player.getKiller();
        if (killer == null && ktPlayer != null) {
            UUID damager = ktPlayer.getRecentDamager(Keksturm.COMBAT_TAG_MILLIS);
            killer = damager != null ? Bukkit.getPlayer(damager) : null;
        }
        this.plugin.handleDeath(player, killer);
    }

    // players of a team respawn in their base, everybody else watches
    @EventHandler
    public void on(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        KtGame game = this.plugin.getGame();
        KtTeam team = game.getTeam(player);
        if (this.plugin.getGamestate() == Gamestate.INGAME && team != null) {
            event.setRespawnLocation(this.plugin.getSpawn(team));
            KtPlayer ktPlayer = game.get(player);
            if (ktPlayer != null) {
                ktPlayer.setSpawnProtection(this.config.getSpawnProtectionMillis());
            }
            Bukkit.getScheduler().runTask(this.plugin, () -> this.plugin.getUpgradeEffects().applyItems(player, team));
            return;
        }
        Location spectator = this.plugin.getSpectatorSpawn();
        if (spectator != null) {
            event.setRespawnLocation(spectator);
        }
    }

    // below the playable area players die at once instead of falling down to the world bottom
    @EventHandler(ignoreCancelled = true)
    public void on(PlayerMoveEvent event) {
        if (!event.hasChangedBlock() || this.plugin.getGamestate() != Gamestate.INGAME) {
            return;
        }
        Player player = event.getPlayer();
        KtGame game = this.plugin.getGame();
        Region bounds = game.getArena().getBounds();
        if (bounds == null || event.getTo().getY() >= bounds.min().y()) {
            return;
        }
        if (game.isPlaying(player)) {
            if (!player.isDead()) {
                player.setHealth(0);
            }
        } else {
            Location spectator = this.plugin.getSpectatorSpawn();
            if (spectator != null && player.getGameMode() != org.bukkit.GameMode.SPECTATOR) {
                player.teleportAsync(spectator);
            }
        }
    }
}
