package de.fel1x.teamcrimx.mlgwars.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.Data;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.enums.Spawns;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.TntMadnessGameType;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.Tournament;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.stats.StatsService;
import de.fel1x.teamcrimx.mlgwars.utils.WinDetection;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Damage rules, kills and deaths.
 */
public class CombatListener implements Listener {

    private static final int KILL_COINS = 100;

    private final MlgWars mlgWars;

    public CombatListener(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    @EventHandler
    public void on(EntityDamageByEntityEvent event) {
        if (this.mlgWars.getGamestateHandler().getGamestate() != Gamestate.INGAME) {
            event.setCancelled(true);
            return;
        }
        if (!(event.getEntity() instanceof Player target)) {
            return;
        }
        Data data = this.mlgWars.getData();

        // bots of the BotPvP kit fight for their owner
        if (event.getDamager() instanceof Zombie zombie && zombie.hasMetadata("botOwner")
                && zombie.getMetadata("botOwner").getFirst().value() instanceof UUID owner) {
            data.getLastHit().put(target.getUniqueId(), owner);
            return;
        }

        Player damager = event.getDamager() instanceof Player player ? player
                : event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter
                ? shooter : null;
        if (damager == null || damager.equals(target)) {
            return;
        }

        GamePlayer gameDamager = data.getGamePlayers().get(damager.getUniqueId());
        GamePlayer gameTarget = data.getGamePlayers().get(target.getUniqueId());
        if (gameDamager == null || gameTarget == null || !gameDamager.isPlayer() || !gameTarget.isPlayer()
                || gameDamager.getPlayerMlgWarsTeamId() == gameTarget.getPlayerMlgWarsTeamId()) {
            event.setCancelled(true);
            return;
        }
        data.getLastHit().put(target.getUniqueId(), damager.getUniqueId());
    }

    @EventHandler
    public void on(EntityDamageEvent event) {
        Gamestate gamestate = this.mlgWars.getGamestateHandler().getGamestate();
        DamageCause cause = event.getCause();
        boolean explosion = cause == DamageCause.ENTITY_EXPLOSION || cause == DamageCause.BLOCK_EXPLOSION;

        if (event.getEntity() instanceof Player player && !this.mlgWars.getData().getPlayers().contains(player)) {
            event.setCancelled(true);
            return;
        }

        // during the protection time only the void and explosions (knock back) do something
        if (gamestate != Gamestate.INGAME && (gamestate != Gamestate.PREGAME || (cause != DamageCause.VOID && !explosion))) {
            event.setCancelled(true);
            return;
        }

        if (explosion) {
            event.setDamage(0.1D);
        } else if (event.getEntity() instanceof Player && this.mlgWars.getGameType() instanceof TntMadnessGameType
                && cause != DamageCause.ENTITY_ATTACK && cause != DamageCause.VOID) {
            event.setDamage(0.1D);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void on(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Data data = this.mlgWars.getData();
        GamePlayer gamePlayer = data.getGamePlayers().get(player.getUniqueId());

        if (gamePlayer == null || !gamePlayer.isPlayer() || !this.mlgWars.getGamestateHandler().isRunning()) {
            event.deathMessage(null);
            event.getDrops().clear();
            return;
        }

        boolean tournament = this.mlgWars.getGameType() instanceof Tournament;
        Player killer = this.findKiller(player);

        if (killer != null) {
            GamePlayer killerGamePlayer = data.getGamePlayers().get(killer.getUniqueId());
            killerGamePlayer.addCoins(KILL_COINS);
            killerGamePlayer.addGameKill();
            killerGamePlayer.incrementStat(StatsService.KILLS);
            this.mlgWars.getScoreboardHandler().updateKills(killer);
            this.mlgWars.getGameType().kill(killer, player);

            killer.sendMessage(Messages.info(Prefix.MLGWARS, "Du hast ", player.displayName(), " getötet ",
                    Messages.text("(+" + KILL_COINS + " Coins)", NamedTextColor.GREEN)));
            event.deathMessage(Messages.info(Prefix.MLGWARS, player.displayName(), " wurde von ",
                    killer.displayName(), " getötet"));

            if (tournament) {
                killerGamePlayer.addTournamentPoints(1);
                killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 2f);
                killer.sendMessage(Messages.info(Prefix.MLGWARS, Messages.text("Eliminierung, +1", NamedTextColor.GREEN), " Punkt"));
            }
        } else {
            event.deathMessage(Messages.info(Prefix.MLGWARS, player.displayName(), " ist gestorben"));
        }

        gamePlayer.incrementStat(StatsService.DEATHS);
        this.mlgWars.getGameType().death(player);

        // out of the round right away - the spectator setup follows after the respawn
        data.getSpectators().add(player);
        data.getPlayers().forEach(alive -> alive.hidePlayer(this.mlgWars, player));
        WinDetection.eliminate(this.mlgWars, gamePlayer);
        this.mlgWars.getSpectatorInventory().refresh();

        if (tournament && this.mlgWars.getGamestateHandler().isRunning()
                && (data.getPlayers().size() == 5 || data.getPlayers().size() == 3)) {
            for (Player alive : data.getPlayers()) {
                data.getGamePlayers().get(alive.getUniqueId()).addTournamentPoints(1);
                alive.playSound(alive.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 2f);
                alive.sendMessage(Messages.info(Prefix.MLGWARS, Messages.text("+1", NamedTextColor.GREEN), " Platzierungspunkt"));
            }
        }

        // skip the death screen
        Bukkit.getScheduler().runTask(this.mlgWars, () -> {
            if (player.isOnline() && player.isDead()) {
                player.spigot().respawn();
            }
        });
    }

    private @Nullable Player findKiller(Player victim) {
        Player killer = victim.getKiller();
        if (killer == null) {
            UUID lastHit = this.mlgWars.getData().getLastHit().get(victim.getUniqueId());
            killer = lastHit != null ? Bukkit.getPlayer(lastHit) : null;
        }
        return killer == null || killer.equals(victim) ? null : killer;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void on(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        GamePlayer gamePlayer = this.mlgWars.getData().getGamePlayers().get(player.getUniqueId());

        if (gamePlayer == null || !this.mlgWars.getGamestateHandler().isRunning()) {
            if (Spawns.LOBBY.getLocation() != null) {
                event.setRespawnLocation(Spawns.LOBBY.getLocation());
            }
            return;
        }

        event.setRespawnLocation(Spawns.SPECTATOR.getLocation());
        Bukkit.getScheduler().runTask(this.mlgWars, () -> {
            if (player.isOnline() && this.mlgWars.getGamestateHandler().isRunning()) {
                gamePlayer.activateSpectatorMode();
            }
        });
    }
}
