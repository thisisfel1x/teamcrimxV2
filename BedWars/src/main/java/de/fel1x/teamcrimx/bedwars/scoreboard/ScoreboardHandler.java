package de.fel1x.teamcrimx.bedwars.scoreboard;

import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.bedwars.game.TeamColor;
import de.fel1x.teamcrimx.bedwars.timer.InGameTimer;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.scoreboard.GameSidebars;
import de.fel1x.teamcrimx.crimxpaper.game.scoreboard.TeamTabList;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.megavex.scoreboardlibrary.api.sidebar.Sidebar;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static de.fel1x.teamcrimx.crimxpaper.game.scoreboard.GameSidebars.value;
import static de.fel1x.teamcrimx.crimxpaper.game.scoreboard.GameSidebars.valueLine;

/**
 * Sidebars, tab list teams and the tab list header (scoreboard-library). During the round the
 * sidebar shows every team with its bed and the number of living players.
 */
public final class ScoreboardHandler {

    private static final Component BED_ALIVE = Component.text("✔ ", NamedTextColor.GREEN);
    private static final Component BED_DESTROYED = Component.text("✘ ", NamedTextColor.RED);

    // lobby layout
    private static final int LOBBY_MAP = valueLine(0);
    private static final int LOBBY_MODE = valueLine(1);
    private static final int LOBBY_PLAYERS = valueLine(2);
    private static final int LOBBY_TEAM = valueLine(3);

    // game layout: time, then the teams
    private static final int GAME_TIME = valueLine(0);
    private static final int GAME_TEAMS_START = 4;
    private static final int MAX_TEAM_LINES = Sidebar.MAX_LINES - GAME_TEAMS_START - 1;

    private final BedWarsMatch match;
    private final BedWarsGame game;
    private final GameSidebars sidebars = new GameSidebars();
    private final TeamTabList<TeamColor> tabList = new TeamTabList<>();
    private boolean ingame;

    public ScoreboardHandler(BedWarsMatch match, BedWarsGame game) {
        this.match = match;
        this.game = game;
        for (BedWarsTeam team : game.getTeams()) {
            this.tabList.addTeam(team.getColor(), team.getShortName(), team.getColor().getNamedColor());
        }
    }

    // ---------------------------------------------------------------- players

    public void handleJoin(Player player) {
        GameSidebars.sendTabList(player, "BedWars", NamedTextColor.RED);
        this.tabList.addViewer(player);
        if (this.ingame) {
            this.showGameSidebar(player);
        } else {
            this.showLobbySidebar(player);
        }
    }

    public void handleQuit(Player player) {
        this.tabList.removeViewer(player);
        this.sidebars.remove(player);
        this.updatePlayers();
    }

    /**
     * Moves the name of the player into the tab list team of their team ({@code null} for spectators).
     */
    public void setTeam(Player player, @Nullable BedWarsTeam team) {
        this.tabList.setTeam(player, team != null ? team.getColor() : null);
        Sidebar sidebar = this.sidebars.get(player);
        if (sidebar != null && !this.ingame) {
            sidebar.line(LOBBY_TEAM, value(team != null ? team.getShortName() : Component.text("Kein Team", NamedTextColor.GRAY)));
        }
    }

    public void closeAll() {
        this.sidebars.closeAll();
        this.tabList.close();
    }

    // ---------------------------------------------------------------- lobby

    private void showLobbySidebar(Player player) {
        Sidebar sidebar = this.sidebars.create(player, "Map:", "Modus:", "Spieler:", "Team:");
        BedWarsPlayer bedWarsPlayer = this.game.get(player);
        BedWarsTeam team = bedWarsPlayer != null ? bedWarsPlayer.getTeam() : null;

        sidebar.line(LOBBY_MAP, value(Component.text(this.game.getArena().getName(), NamedTextColor.GOLD)));
        sidebar.line(LOBBY_MODE, value(Component.text(this.game.getArena().getMode().getName(), NamedTextColor.AQUA)));
        sidebar.line(LOBBY_PLAYERS, this.playersLine());
        sidebar.line(LOBBY_TEAM, value(team != null ? team.getShortName() : Component.text("Kein Team", NamedTextColor.GRAY)));
        sidebar.addPlayer(player);
    }

    public void updateMap() {
        if (this.ingame) {
            return;
        }
        Component map = value(Component.text(this.game.getArena().getName(), NamedTextColor.GOLD));
        this.sidebars.setLine(LOBBY_MAP, map);
    }

    public void updatePlayers() {
        if (this.ingame) {
            return;
        }
        Component line = this.playersLine();
        this.sidebars.setLine(LOBBY_PLAYERS, line);
    }

    private Component playersLine() {
        return value(Component.text()
                .append(Component.text(this.game.getLobbyPlayers().size(), NamedTextColor.GREEN))
                .append(Component.text("/", NamedTextColor.DARK_GRAY))
                .append(Component.text(this.game.getArena().getMode().getSlots(), NamedTextColor.RED)).build());
    }

    // ---------------------------------------------------------------- game

    public void startGame() {
        this.ingame = true;
        for (Player player : this.match.members()) {
            this.showGameSidebar(player);
            BedWarsPlayer bedWarsPlayer = this.game.get(player);
            this.setTeam(player, bedWarsPlayer != null ? bedWarsPlayer.getTeam() : null);
        }
    }

    public void endGame() {
        this.sidebars.closeAll();
    }

    private void showGameSidebar(Player player) {
        Sidebar sidebar = this.sidebars.create(player, "Zeit:");
        sidebar.line(GAME_TIME, value(Component.text("00:00", NamedTextColor.YELLOW)));
        this.drawTeams(player, sidebar);
        sidebar.addPlayer(player);
    }

    public void updateTime(int seconds) {
        Component line = value(Component.text(InGameTimer.format(seconds), NamedTextColor.YELLOW));
        this.sidebars.setLine(GAME_TIME, line);
    }

    /**
     * Redraws the team lines (bed destroyed, player died or left).
     */
    public void updateTeams() {
        for (Map.Entry<UUID, Sidebar> entry : this.sidebars.all().entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                this.drawTeams(player, entry.getValue());
            }
        }
    }

    // with 16 teams not all fit: living teams first, the own team always
    private void drawTeams(Player player, Sidebar sidebar) {
        BedWarsPlayer bedWarsPlayer = this.game.get(player);
        BedWarsTeam own = bedWarsPlayer != null ? bedWarsPlayer.getTeam() : null;

        List<BedWarsTeam> shown = new ArrayList<>(this.game.getTeams().stream().filter(team -> !team.getMembers().isEmpty()
                || this.game.getTeams().size() <= MAX_TEAM_LINES).toList());
        if (shown.size() > MAX_TEAM_LINES) {
            shown.sort((first, second) -> Boolean.compare(first.isEliminated(), second.isEliminated()));
            List<BedWarsTeam> limited = new ArrayList<>(shown.subList(0, MAX_TEAM_LINES));
            if (own != null && !limited.contains(own)) {
                limited.set(MAX_TEAM_LINES - 1, own);
            }
            shown = limited;
        }

        int line = GAME_TEAMS_START;
        for (BedWarsTeam team : shown) {
            sidebar.line(line++, this.teamLine(team, team == own));
        }
        sidebar.line(line++, Component.empty());
        while (line < Sidebar.MAX_LINES) {
            sidebar.line(line++, null);
        }
    }

    private Component teamLine(BedWarsTeam team, boolean own) {
        if (team.isEliminated()) {
            return Component.text()
                    .append(own ? Component.text("» ", NamedTextColor.DARK_GRAY) : Component.text("  "))
                    .append(BED_DESTROYED)
                    .append(Component.text(team.getColor().getDisplayName(), NamedTextColor.DARK_GRAY)).build();
        }
        return Component.text()
                .append(own ? Component.text("» ", NamedTextColor.DARK_GRAY) : Component.text("  "))
                .append(team.isBedAlive() ? BED_ALIVE : BED_DESTROYED)
                .append(team.getShortName())
                .append(Prefix.SEPARATOR)
                .append(Component.text(this.game.getAliveMembers(team), NamedTextColor.WHITE)).build();
    }
}
