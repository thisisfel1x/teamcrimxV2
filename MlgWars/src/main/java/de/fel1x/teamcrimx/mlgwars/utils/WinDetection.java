package de.fel1x.teamcrimx.mlgwars.utils;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchEndingTimer;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.mlgwars.Data;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.Tournament;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.objects.MlgWarsTeam;
import de.fel1x.teamcrimx.mlgwars.stats.StatsService;
import me.libraryaddict.disguise.DisguiseAPI;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Removes players from the round and decides when it is over. Solo and team rounds follow the
 * same rule: the last team with a living member wins.
 */
public final class WinDetection {

    private static final int WIN_COINS = 100;
    private static final Sound ROUND_END_SOUND = Sound.sound(org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, Sound.Source.MASTER, 1f, 0.5f);

    private WinDetection() {
    }

    /**
     * Takes a player out of the round (death or quit) and ends the round if only one team is left.
     */
    public static void eliminate(MlgWarsMatch match, GamePlayer gamePlayer) {
        Data data = match.getData();
        Player player = gamePlayer.getPlayer();

        gamePlayer.disableKit();
        data.getPlayers().remove(player);
        data.getLastHit().remove(player.getUniqueId());
        if (DisguiseAPI.isDisguised(player)) {
            DisguiseAPI.undisguiseToAll(player);
        }

        MlgWarsTeam team = gamePlayer.getTeam();
        if (team != null) {
            team.getAlivePlayers().remove(player);
            if (team.getAlivePlayers().isEmpty()) {
                data.getGameTeams().remove(team.getId());
            }
        }

        int playersLeft = data.getPlayers().size();
        if (playersLeft > 1) {
            Component message = Messages.success(Prefix.MLGWARS, playersLeft + " Spieler verbleiben");
            if (match.getTeamSize() > 1) {
                message = message.append(Messages.text(" (" + data.getGameTeams().size() + " Teams)", NamedTextColor.DARK_GRAY));
            }
            match.broadcast(message);
        }
        match.getScoreboardHandler().updatePlayers();
        match.changed();
        check(match);
    }

    /**
     * Ends the round if at most one team is left.
     */
    public static void check(MlgWarsMatch match) {
        if (!match.getGamestateHandler().isRunning() || match.getData().getGameTeams().size() > 1) {
            return;
        }
        // a test round with one team goes on until that team is gone
        if (match.isSoloStart() && match.getData().getGameTeams().size() == 1) {
            return;
        }
        MlgWarsTeam winner = match.getData().getGameTeams().values().stream().findFirst().orElse(null);
        finish(match, winner);
    }

    private static void finish(MlgWarsMatch match, @Nullable MlgWarsTeam winner) {
        Data data = match.getData();
        match.getGameType().finish();

        Component title;
        if (winner == null) {
            title = Component.text("Niemand", NamedTextColor.RED);
        } else {
            List<Player> winners = winner.getTeamPlayers().stream().filter(match::contains).toList();
            for (Player player : winners) {
                GamePlayer gamePlayer = data.getGamePlayers().get(player.getUniqueId());
                gamePlayer.addCoins(WIN_COINS);
                gamePlayer.incrementStat(StatsService.GAMES_WON);
                player.sendMessage(Messages.info(Prefix.MLGWARS, "Du hast das Spiel gewonnen! ",
                        Messages.text("(+" + WIN_COINS + " Coins)", NamedTextColor.GREEN)));
                if (match.getGameType() instanceof Tournament) {
                    gamePlayer.addTournamentPoints(1);
                    player.sendMessage(Messages.info(Prefix.MLGWARS, Messages.text("Win, +1", NamedTextColor.GREEN), " Punkt"));
                }
            }
            if (match.getTeamSize() > 1) {
                title = winner.getDisplayName();
                match.broadcast(Messages.info(Prefix.MLGWARS, "Das ", winner.getDisplayName(),
                        Messages.text(" (", NamedTextColor.DARK_GRAY),
                        Component.join(JoinConfiguration.commas(true), winners.stream().map(Player::displayName).toList()),
                        Messages.text(")", NamedTextColor.DARK_GRAY), " hat das Spiel ",
                        Messages.text("gewonnen", NamedTextColor.GREEN)));
            } else {
                title = winners.isEmpty() ? Component.text("Niemand", NamedTextColor.RED) : winners.getFirst().displayName();
            }
        }

        match.getScoreboardHandler().stopTeams();
        data.getSpectators().clear();
        data.getLastHit().clear();
        for (Player player : match.members()) {
            GamePlayer gamePlayer = data.getGamePlayers().get(player.getUniqueId());
            if (gamePlayer != null) {
                gamePlayer.disableKit();
            }
            if (DisguiseAPI.isDisguised(player)) {
                DisguiseAPI.undisguiseToAll(player);
            }
            match.getScoreboardHandler().remove(player);
            // the death that ended the round is still being handled: healing now would leave the client
            // on the death screen, the respawn brings the player to the waiting lobby (CombatListener)
            if (player.isDead()) {
                continue;
            }
            if (gamePlayer != null) {
                gamePlayer.reset();
            }
            player.teleport(match.getLobbySpawn());
        }
        match.audience().playSound(ROUND_END_SOUND, Sound.Emitter.self());
        Titles.send(match.audience(), title, Component.text("hat das Spiel gewonnen!", NamedTextColor.GRAY), 10, 50, 10);
        match.startTimer(new MatchEndingTimer<>(match, Gamestate.ENDING, Prefix.MLGWARS));

        // the animation needs the winners at their final position
        if (winner != null) {
            winner.getTeamPlayers().stream().filter(match::contains)
                    .forEach(CrimxPaper.getInstance().getCosmeticManager()::playWinAnimation);
        }
    }
}
