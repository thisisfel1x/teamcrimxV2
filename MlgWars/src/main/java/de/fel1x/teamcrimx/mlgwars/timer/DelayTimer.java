package de.fel1x.teamcrimx.mlgwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.mlgwars.Data;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.SoloGameType;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.TeamGameType;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.objects.MlgWarsTeam;
import de.fel1x.teamcrimx.mlgwars.stats.StatsService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Starts the round: builds the final teams, teleports everybody to their island, hands out the
 * kits and counts down while nobody can move.
 */
public class DelayTimer extends GameTimer<MlgWars, Gamestate> {

    private int countdown;

    public DelayTimer(MlgWars mlgWars) {
        super(mlgWars, Gamestate.DELAY, 20L);
    }

    @Override
    protected void onStart() {
        Data data = this.plugin.getData();
        boolean specialMode = this.plugin.getGameType().getClass() != SoloGameType.class
                && this.plugin.getGameType().getClass() != TeamGameType.class;
        this.countdown = specialMode ? 8 : 5;

        this.plugin.publishServiceState();
        this.assignTeams(data);
        this.teleportTeams(data);

        for (Player player : data.getPlayers()) {
            GamePlayer gamePlayer = data.getGamePlayers().get(player.getUniqueId());

            player.closeInventory();
            player.getInventory().clear();
            player.setGameMode(GameMode.SURVIVAL);
            player.setLevel(0);
            player.setExp(0f);
            CrimxPaper.getInstance().getCosmeticManager().stopActive(player);

            try {
                gamePlayer.getSelectedKit().create(player, this.plugin).initializeKit();
            } catch (RuntimeException exception) {
                this.plugin.getSLF4JLogger().error("Could not initialize kit of {}", player.getName(), exception);
                player.sendMessage(Messages.error(Prefix.MLGWARS, "Dein Kit konnte nicht geladen werden"));
            }

            gamePlayer.incrementStat(StatsService.GAMES_PLAYED);
            this.plugin.getScoreboardHandler().setIngameScoreboard(player);
        }

        // team prefixes replace the rank name tags for the duration of the round
        CrimxPaper.getInstance().getRankService().setNameTagsEnabled(false);
        this.plugin.getScoreboardHandler().startTeams();
        this.plugin.getGameType().gameInit();
    }

    // everybody without a team joins one; in team rounds started teams are filled up first
    private void assignTeams(Data data) {
        for (Player player : data.getPlayers()) {
            GamePlayer gamePlayer = data.getGamePlayers().get(player.getUniqueId());
            if (gamePlayer.getTeam() != null) {
                continue;
            }
            data.getGameTeams().values().stream()
                    .filter(team -> !team.isFull())
                    .max(Comparator.comparingInt(team -> team.getTeamPlayers().size()))
                    .ifPresent(gamePlayer::setTeam);
        }

        data.getGameTeams().values().removeIf(team -> {
            team.getTeamPlayers().removeIf(member -> !member.isOnline());
            team.getAlivePlayers().clear();
            team.getAlivePlayers().addAll(team.getTeamPlayers());
            return team.getAlivePlayers().isEmpty();
        });
    }

    // every team gets its own random island
    private void teleportTeams(Data data) {
        List<Location> spawns = new ArrayList<>(data.getPlayerSpawns());
        Collections.shuffle(spawns);

        int index = 0;
        for (MlgWarsTeam team : data.getGameTeams().values()) {
            Location spawn = spawns.get(index++ % spawns.size());
            team.getAlivePlayers().forEach(member -> member.teleport(spawn));
        }
    }

    @Override
    protected void tick() {
        switch (this.countdown) {
            case 8 -> Titles.send(Bukkit.getServer(),
                    Component.text(this.plugin.getGameType().getGameTypeName(), NamedTextColor.DARK_PURPLE),
                    Component.text("Ausgewählter Modus", NamedTextColor.GRAY), 10, 30, 10);
            case 5, 4 -> Bukkit.broadcast(Messages.info(Prefix.MLGWARS, "Das Spiel startet in ", seconds(this.countdown)));
            case 3, 2, 1 -> {
                Bukkit.broadcast(Messages.info(Prefix.MLGWARS, "Das Spiel startet in ", seconds(this.countdown)));
                NamedTextColor color = this.countdown == 3 ? NamedTextColor.GREEN
                        : this.countdown == 2 ? NamedTextColor.YELLOW : NamedTextColor.RED;
                Titles.sendTitle(Bukkit.getServer(),
                        Component.text(this.countdown, color, TextDecoration.BOLD), 0, 25, 5);
            }
            case 0 -> {
                Bukkit.broadcast(Messages.success(Prefix.MLGWARS, "Das Spiel beginnt!"));
                Titles.sendTitle(Bukkit.getServer(),
                        Component.text("GO!", NamedTextColor.GREEN, TextDecoration.BOLD), 0, 20, 10);
                playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 1f);
                this.plugin.startTimer(new PreGameTimer(this.plugin));
                return;
            }
            default -> {
            }
        }

        playSound(Sound.BLOCK_NOTE_BLOCK_HARP, 1f, 0.5f + this.countdown * 0.15f);
        this.countdown--;
    }
}
