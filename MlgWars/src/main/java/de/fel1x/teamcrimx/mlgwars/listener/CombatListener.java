package de.fel1x.teamcrimx.mlgwars.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.Data;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.TntMadnessGameType;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.Tournament;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.stats.StatsService;
import de.fel1x.teamcrimx.mlgwars.utils.WinDetection;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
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
 * Damage rules, kills and deaths. Every event asks the match of the world or player.
 */
public class CombatListener implements Listener {

    private static final int KILL_COINS = 100;
    private static final Sound POINT_SOUND = Sound.sound(org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, Sound.Source.PLAYER, 1f, 2f);

    private final MlgWars mlgWars;

    public CombatListener(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    @EventHandler
    public void on(EntityDamageByEntityEvent event) {
        MlgWarsMatch match = this.mlgWars.getMatch(event.getEntity());
        if (match == null || match.getGamestateHandler().getGamestate() != Gamestate.INGAME) {
            event.setCancelled(true);
            return;
        }
        if (!(event.getEntity() instanceof Player target)) {
            return;
        }
        Data data = match.getData();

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
        GamePlayer gameDamager = data.get(damager);
        GamePlayer gameTarget = data.get(target);
        if (gameDamager == null || gameTarget == null || !gameDamager.isPlayer() || !gameTarget.isPlayer()
                || gameDamager.getPlayerMlgWarsTeamId() == gameTarget.getPlayerMlgWarsTeamId()) {
            event.setCancelled(true);
            return;
        }
        data.getLastHit().put(target.getUniqueId(), damager.getUniqueId());
    }

    @EventHandler
    public void on(EntityDamageEvent event) {
        MlgWarsMatch match = this.mlgWars.getMatch(event.getEntity());
        if (match == null) {
            event.setCancelled(true);
            return;
        }
        Gamestate gamestate = match.getGamestateHandler().getGamestate();
        DamageCause cause = event.getCause();
        boolean explosion = cause == DamageCause.ENTITY_EXPLOSION || cause == DamageCause.BLOCK_EXPLOSION;

        if (event.getEntity() instanceof Player player && !match.getData().getPlayers().contains(player)) {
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
        } else if (event.getEntity() instanceof Player && match.getGameType() instanceof TntMadnessGameType
                && cause != DamageCause.ENTITY_ATTACK && cause != DamageCause.VOID) {
            event.setDamage(0.1D);
        }
    }

    // before the match manager (registered later), which forwards the death message to the match
    @EventHandler(priority = EventPriority.HIGHEST)
    public void on(PlayerDeathEvent event) {
        Player player = event.getEntity();
        MlgWarsMatch match = this.mlgWars.getMatch(player);
        GamePlayer gamePlayer = match != null ? match.getData().get(player) : null;
        if (match == null || gamePlayer == null || !gamePlayer.isPlayer() || !match.getGamestateHandler().isRunning()) {
            event.deathMessage(null);
            event.getDrops().clear();
            if (match != null) {
                respawnNextTick(match, player);
            }
            return;
        }
        Data data = match.getData();
        boolean tournament = match.getGameType() instanceof Tournament;

        Player killer = this.findKiller(match, player);
        if (killer != null) {
            GamePlayer killerGamePlayer = data.get(killer);
            killerGamePlayer.addCoins(KILL_COINS);
            killerGamePlayer.addGameKill();
            killerGamePlayer.incrementStat(StatsService.KILLS);
            match.getScoreboardHandler().updateKills(killer);
            match.getGameType().kill(killer, player);
            killer.sendMessage(Messages.info(Prefix.MLGWARS, "Du hast ", player.displayName(), " getötet ",
                    Messages.text("(+" + KILL_COINS + " Coins)", NamedTextColor.GREEN)));
            event.deathMessage(Messages.info(Prefix.MLGWARS, player.displayName(), " wurde von ",
                    killer.displayName(), " getötet"));
            if (tournament) {
                killerGamePlayer.addTournamentPoints(1);
                killer.playSound(POINT_SOUND, Sound.Emitter.self());
                killer.sendMessage(Messages.info(Prefix.MLGWARS, Messages.text("Eliminierung, +1", NamedTextColor.GREEN), " Punkt"));
            }
        } else {
            event.deathMessage(Messages.info(Prefix.MLGWARS, player.displayName(), " ist gestorben"));
        }

        gamePlayer.incrementStat(StatsService.DEATHS);
        match.getGameType().death(player);
        // out of the round right away - the spectator setup follows after the respawn
        data.getSpectators().add(player);
        data.getPlayers().forEach(alive -> alive.hidePlayer(this.mlgWars, player));
        WinDetection.eliminate(match, gamePlayer);
        match.getSpectatorInventory().refresh();

        if (tournament && match.getGamestateHandler().isRunning()
                && (data.getPlayers().size() == 5 || data.getPlayers().size() == 3)) {
            for (Player alive : data.getPlayers()) {
                data.get(alive).addTournamentPoints(1);
            }
            Audience survivors = Audience.audience(data.getPlayers());
            survivors.playSound(POINT_SOUND, Sound.Emitter.self());
            survivors.sendMessage(Messages.info(Prefix.MLGWARS, Messages.text("+1", NamedTextColor.GREEN), " Platzierungspunkt"));
        }

        respawnNextTick(match, player);
    }

    // skips the death screen
    private static void respawnNextTick(MlgWarsMatch match, Player player) {
        match.tasks().run(() -> {
            if (player.isOnline() && player.isDead()) {
                player.spigot().respawn();
            }
        });
    }

    private @Nullable Player findKiller(MlgWarsMatch match, Player victim) {
        Player killer = victim.getKiller();
        if (killer == null) {
            UUID lastHit = match.getData().getLastHit().get(victim.getUniqueId());
            killer = lastHit != null ? Bukkit.getPlayer(lastHit) : null;
        }
        return killer == null || killer.equals(victim) || !match.contains(killer) ? null : killer;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void on(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        MlgWarsMatch match = this.mlgWars.getMatch(player);
        if (match == null) {
            return;
        }
        GamePlayer gamePlayer = match.getData().get(player);
        if (gamePlayer == null || !match.getGamestateHandler().isRunning()) {
            event.setRespawnLocation(match.getLobbySpawn());
            // died with the last kill of the round: reset like everybody else at the end (WinDetection)
            if (gamePlayer != null && match.getGamestateHandler().getGamestate() == Gamestate.ENDING) {
                match.tasks().run(() -> {
                    if (player.isOnline() && match.contains(player)) {
                        gamePlayer.reset();
                    }
                });
            }
            return;
        }
        event.setRespawnLocation(match.getSpectatorSpawn());
        match.tasks().run(() -> {
            if (player.isOnline() && match.contains(player) && match.getGamestateHandler().isRunning()) {
                gamePlayer.activateSpectatorMode();
            }
        });
    }
}
