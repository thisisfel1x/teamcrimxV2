package de.fel1x.teamcrimx.mlgwars.utils;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.mlgwars.Data;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.enums.Spawns;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.Tournament;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.objects.MlgWarsTeam;
import de.fel1x.teamcrimx.mlgwars.stats.StatsService;
import de.fel1x.teamcrimx.crimxpaper.game.timer.EndingTimer;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import me.libraryaddict.disguise.DisguiseAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Removes players from the round and decides when it is over. Solo and team rounds follow the
 * same rule: the last team with a living member wins.
 */
public final class WinDetection {

    private static final int WIN_COINS = 100;

    private WinDetection() {
    }

    /**
     * Takes a player out of the round (death or quit) and ends the round if only one team is left.
     */
    public static void eliminate(MlgWars mlgWars, GamePlayer gamePlayer) {
        Data data = mlgWars.getData();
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
            if (mlgWars.getTeamSize() > 1) {
                message = message.append(Messages.text(" (" + data.getGameTeams().size() + " Teams)", NamedTextColor.DARK_GRAY));
            }
            Bukkit.broadcast(message);
        }

        mlgWars.getScoreboardHandler().updatePlayers();
        check(mlgWars);
    }

    /**
     * Ends the round if at most one team is left.
     */
    public static void check(MlgWars mlgWars) {
        if (!mlgWars.getGamestateHandler().isRunning()) {
            return;
        }
        if (Bukkit.getOnlinePlayers().isEmpty()) {
            Bukkit.getServer().shutdown();
            return;
        }

        Data data = mlgWars.getData();
        if (data.getGameTeams().size() > 1) {
            return;
        }

        MlgWarsTeam winner = data.getGameTeams().values().stream().findFirst().orElse(null);
        finish(mlgWars, winner);
    }

    private static void finish(MlgWars mlgWars, @Nullable MlgWarsTeam winner) {
        Data data = mlgWars.getData();
        mlgWars.getGameType().finish();

        Component title;
        if (winner == null) {
            title = Component.text("Niemand", NamedTextColor.RED);
        } else {
            List<Player> winners = winner.getTeamPlayers().stream().filter(Player::isOnline).toList();
            for (Player player : winners) {
                GamePlayer gamePlayer = data.getGamePlayers().get(player.getUniqueId());
                gamePlayer.addCoins(WIN_COINS);
                gamePlayer.incrementStat(StatsService.GAMES_WON);
                player.sendMessage(Messages.info(Prefix.MLGWARS, "Du hast das Spiel gewonnen! ",
                        Messages.text("(+" + WIN_COINS + " Coins)", NamedTextColor.GREEN)));
                if (mlgWars.getGameType() instanceof Tournament) {
                    gamePlayer.addTournamentPoints(1);
                    player.sendMessage(Messages.info(Prefix.MLGWARS, Messages.text("Win, +1", NamedTextColor.GREEN), " Punkt"));
                }
            }

            if (mlgWars.getTeamSize() > 1) {
                title = winner.getDisplayName();
                Bukkit.broadcast(Messages.info(Prefix.MLGWARS, "Das ", winner.getDisplayName(),
                        Messages.text(" (", NamedTextColor.DARK_GRAY),
                        Component.join(JoinConfiguration.commas(true), winners.stream().map(Player::displayName).toList()),
                        Messages.text(")", NamedTextColor.DARK_GRAY), " hat das Spiel ",
                        Messages.text("gewonnen", NamedTextColor.GREEN)));
            } else {
                title = winners.isEmpty() ? Component.text("Niemand", NamedTextColor.RED) : winners.getFirst().displayName();
            }
        }

        mlgWars.getScoreboardHandler().stopTeams();
        data.getSpectators().clear();
        data.getLastHit().clear();

        for (Player player : Bukkit.getOnlinePlayers()) {
            GamePlayer gamePlayer = data.getGamePlayers().get(player.getUniqueId());
            gamePlayer.disableKit();
            gamePlayer.reset();
            gamePlayer.teleport(Spawns.LOBBY);
            if (DisguiseAPI.isDisguised(player)) {
                DisguiseAPI.undisguiseToAll(player);
            }

            mlgWars.getScoreboardHandler().remove(player);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 0.5f);
        }
        CrimxPaper.getInstance().getRankService().setNameTagsEnabled(true);
        Titles.send(Bukkit.getServer(), title, Component.text("hat das Spiel gewonnen!", NamedTextColor.GRAY), 10, 50, 10);

        mlgWars.startTimer(new EndingTimer<>(mlgWars, Gamestate.ENDING, Prefix.MLGWARS, mlgWars.getConfig().getString("lobby-task", "Lobby")));

        // the animation needs the winners at their final position
        if (winner != null) {
            winner.getTeamPlayers().stream().filter(Player::isOnline)
                    .forEach(CrimxPaper.getInstance().getCosmeticManager()::playWinAnimation);
        }
    }
}
