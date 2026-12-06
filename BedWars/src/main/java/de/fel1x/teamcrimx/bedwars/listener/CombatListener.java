package de.fel1x.teamcrimx.bedwars.listener;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.bedwars.special.TntSheep;
import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * Damage, kills, deaths and respawns.
 * <p>
 * Every hit by an enemy (melee, arrow, TNT, TNT sheep) is remembered; dying to the void or fall
 * damage within {@link BedWars#COMBAT_TAG_MILLIS} counts as a kill of that enemy. There is no
 * friendly fire and no damage between players of different matches.
 */
public class CombatListener implements Listener {

    private static final double MAX_PEARL_DAMAGE = 4;

    private final BedWars bedWars;

    public CombatListener(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        if (this.bedWars.isShop(entity)) {
            event.setCancelled(true);
            return;
        }
        if (!(entity instanceof Player player)) {
            return;
        }
        BedWarsMatch match = this.bedWars.getMatch(player);
        if (match == null || match.getGameOrNull() == null) {
            // on the way into a match or back to the lobby
            event.setCancelled(true);
            return;
        }
        BedWarsGame game = match.getGame();
        BedWarsPlayer bedWarsPlayer = game.get(player);
        if (match.getGamestate() != Gamestate.INGAME || bedWarsPlayer == null || !game.isAlive(player)) {
            event.setCancelled(true);
            // somebody fell out of the waiting lobby
            if (event.getCause() == EntityDamageEvent.DamageCause.VOID) {
                Location spectator = match.getSpectatorSpawn();
                player.teleportAsync(match.getGamestate().isLobbyPhase() || spectator == null ? match.getLobbySpawn() : spectator);
            }
            return;
        }
        if (bedWarsPlayer.hasSpawnProtection()) {
            event.setCancelled(true);
            return;
        }
        if (event.getDamageSource().getDamageType() == DamageType.ENDER_PEARL) {
            event.setDamage(Math.min(event.getDamage(), MAX_PEARL_DAMAGE));
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void on(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = this.resolveAttacker(event.getDamageSource().getCausingEntity(), event.getDamager());
        if (attacker == null || attacker == victim) {
            return;
        }
        BedWarsMatch match = this.bedWars.getMatch(victim);
        if (match == null || match != this.bedWars.getMatch(attacker) || match.getGameOrNull() == null) {
            event.setCancelled(true);
            return;
        }
        BedWarsGame game = match.getGame();
        BedWarsPlayer attackerPlayer = game.get(attacker);
        BedWarsPlayer victimPlayer = game.get(victim);
        if (attackerPlayer == null || victimPlayer == null || !game.isAlive(attacker)) {
            event.setCancelled(true);
            return;
        }
        if (attackerPlayer.getTeam() == victimPlayer.getTeam()) {
            event.setCancelled(true);
            return;
        }
        victimPlayer.recordDamage(attacker.getUniqueId());
    }

    /**
     * @return the player behind a hit: the player itself, the shooter of a projectile, the igniter
     * of TNT or the owner of a TNT sheep
     */
    private @Nullable Player resolveAttacker(@Nullable Entity causing, Entity direct) {
        for (Entity entity : new Entity[]{causing, direct}) {
            if (entity instanceof Player player) {
                return player;
            }
            if (entity instanceof TNTPrimed tnt && tnt.getSource() instanceof Player player) {
                return player;
            }
            UUID owner = entity != null ? TntSheep.getOwner(entity) : null;
            if (owner != null) {
                return Bukkit.getPlayer(owner);
            }
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void on(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        event.deathMessage(null);
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setKeepInventory(false);
        BedWarsMatch match = this.bedWars.getMatch(player);
        if (match == null || match.getGamestate() != Gamestate.INGAME) {
            return;
        }

        BedWarsPlayer bedWarsPlayer = match.getGame().get(player);
        Player killer = player.getKiller();
        if (killer == null && bedWarsPlayer != null) {
            UUID damager = bedWarsPlayer.getRecentDamager(BedWars.COMBAT_TAG_MILLIS);
            killer = damager != null ? Bukkit.getPlayer(damager) : null;
        }
        if (killer != null && !match.contains(killer)) {
            killer = null;
        }
        match.handleDeath(player, killer);
    }

    // players with bed respawn on their island, everybody else watches
    @EventHandler
    public void on(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        BedWarsMatch match = this.bedWars.getMatch(player);
        if (match == null || match.getGameOrNull() == null) {
            return;
        }
        if (match.getGamestate() != Gamestate.INGAME) {
            Location spectator = match.getSpectatorSpawn();
            event.setRespawnLocation(spectator != null ? spectator : match.getLobbySpawn());
            return;
        }
        BedWarsGame game = match.getGame();
        BedWarsPlayer bedWarsPlayer = game.get(player);
        BedWarsTeam team = bedWarsPlayer != null ? bedWarsPlayer.getTeam() : null;

        if (team != null && bedWarsPlayer.isAlive()) {
            Position spawn = Objects.requireNonNull(team.getConfig().getSpawn());
            event.setRespawnLocation(game.toLocation(spawn));
            bedWarsPlayer.setSpawnProtection(match.getSpawnProtectionMillis());
            return;
        }
        Location spectator = match.getSpectatorSpawn();
        if (spectator != null) {
            event.setRespawnLocation(spectator);
        }
        match.tasks().run(() -> {
            if (match.contains(player)) {
                match.makeSpectator(player);
            }
        });
    }

    // below the playable area players die at once instead of falling down to the world bottom
    @EventHandler(ignoreCancelled = true)
    public void on(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        Player player = event.getPlayer();
        BedWarsMatch match = this.bedWars.getMatch(player);
        if (match == null || match.getGamestate() != Gamestate.INGAME || player.getWorld() != match.getGame().getWorld()) {
            return;
        }
        BlockPos min = match.getGame().getArena().getBoundsMin();
        if (min == null || event.getTo().getY() >= min.y()) {
            return;
        }
        if (match.getGame().isAlive(player)) {
            if (!player.isDead()) {
                player.setHealth(0);
            }
        } else {
            Location spectator = match.getSpectatorSpawn();
            if (spectator != null && player.getGameMode() != org.bukkit.GameMode.SPECTATOR) {
                player.teleportAsync(spectator);
            }
        }
    }
}
