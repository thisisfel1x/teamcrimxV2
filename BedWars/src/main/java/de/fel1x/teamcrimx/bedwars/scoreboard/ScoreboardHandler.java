package de.fel1x.teamcrimx.bedwars.scoreboard;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.bedwars.game.TeamColor;
import de.fel1x.teamcrimx.bedwars.timer.InGameTimer;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.megavex.scoreboardlibrary.api.sidebar.Sidebar;
import net.megavex.scoreboardlibrary.api.team.ScoreboardTeam;
import net.megavex.scoreboardlibrary.api.team.TeamDisplay;
import net.megavex.scoreboardlibrary.api.team.TeamManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sidebars, tab list teams and the tab list header (scoreboard-library). During the round the
 * sidebar shows every team with its bed and the number of living players.
 */
public final class ScoreboardHandler {

    private static final Component TITLE = Component.text()
            .append(Component.text("» ", NamedTextColor.DARK_GRAY))
            .append(Component.text("teamcrimx", NamedTextColor.AQUA))
            .append(Component.text("DE", NamedTextColor.AQUA, TextDecoration.BOLD))
            .append(Component.text(" «", NamedTextColor.DARK_GRAY)).build();
    private static final Component HEADER = Component.text().append(Component.newline()).append(TITLE)
            .append(Component.newline()).build();
    private static final Component FOOTER = Component.text().append(Component.newline())
            .append(Component.text("BedWars", NamedTextColor.RED)).append(Component.newline()).build();
    private static final Component BED_ALIVE = Component.text("✔ ", NamedTextColor.GREEN);
    private static final Component BED_DESTROYED = Component.text("✘ ", NamedTextColor.RED);

    // lobby layout
    private static final int LOBBY_MAP = 2;
    private static final int LOBBY_MODE = 5;
    private static final int LOBBY_PLAYERS = 8;
    private static final int LOBBY_TEAM = 11;

    // game layout: time, then the teams
    private static final int GAME_TIME = 2;
    private static final int GAME_TEAMS_START = 4;
    private static final int MAX_TEAM_LINES = Sidebar.MAX_LINES - GAME_TEAMS_START - 1;

    private final BedWarsGame game;
    private final Map<UUID, Sidebar> sidebars = new HashMap<>();
    private final TeamManager teamManager;
    private final Map<TeamColor, ScoreboardTeam> teams = new EnumMap<>(TeamColor.class);
    private boolean ingame;

    public ScoreboardHandler(BedWars bedWars, BedWarsGame game) {
        this.game = game;
        this.teamManager = CrimxPaper.getInstance().getScoreboardLibrary().createTeamManager();

        // the client sorts the tab list by team name
        for (BedWarsTeam team : game.getTeams()) {
            ScoreboardTeam scoreboardTeam = this.teamManager.createIfAbsent(String.format("%02d_%s",
                    team.getColor().ordinal(), team.getColor().name()));
            TeamDisplay display = scoreboardTeam.defaultDisplay();
            display.prefix(Component.text().append(team.getShortName()).append(Component.text(" | ", NamedTextColor.DARK_GRAY)).build());
            display.playerColor(team.getColor().getNamedColor());
            display.friendlyFire(false);
            this.teams.put(team.getColor(), scoreboardTeam);
        }
    }

    // ---------------------------------------------------------------- players

    public void handleJoin(Player player) {
        player.sendPlayerListHeaderAndFooter(HEADER, FOOTER);
        this.teamManager.addPlayer(player);
        if (this.ingame) {
            this.showGameSidebar(player);
        } else {
            this.showLobbySidebar(player);
        }
    }

    public void handleQuit(Player player) {
        this.setTeam(player, null);
        this.teamManager.removePlayer(player);
        Sidebar sidebar = this.sidebars.remove(player.getUniqueId());
        if (sidebar != null) {
            sidebar.close();
        }
        this.updatePlayers();
    }

    /**
     * Moves the name of the player into the tab list team of their team ({@code null} for spectators).
     */
    public void setTeam(Player player, @Nullable BedWarsTeam team) {
        this.teams.values().forEach(scoreboardTeam -> scoreboardTeam.defaultDisplay().removeEntry(player.getName()));
        if (team != null) {
            this.teams.get(team.getColor()).defaultDisplay().addEntry(player.getName());
        }
        Sidebar sidebar = this.sidebars.get(player.getUniqueId());
        if (sidebar != null && !this.ingame) {
            sidebar.line(LOBBY_TEAM, value(team != null ? team.getShortName() : Component.text("Kein Team", NamedTextColor.GRAY)));
        }
    }

    public void closeAll() {
        this.sidebars.values().forEach(Sidebar::close);
        this.sidebars.clear();
        this.teamManager.close();
    }

    // ---------------------------------------------------------------- lobby

    private void showLobbySidebar(Player player) {
        Sidebar sidebar = this.create(player, "Map:", "Modus:", "Spieler:", "Team:");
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
        this.sidebars.values().forEach(sidebar -> sidebar.line(LOBBY_MAP, map));
    }

    public void updatePlayers() {
        if (this.ingame) {
            return;
        }
        Component line = this.playersLine();
        this.sidebars.values().forEach(sidebar -> sidebar.line(LOBBY_PLAYERS, line));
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
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.showGameSidebar(player);
            BedWarsPlayer bedWarsPlayer = this.game.get(player);
            this.setTeam(player, bedWarsPlayer != null ? bedWarsPlayer.getTeam() : null);
        }
    }

    public void endGame() {
        this.sidebars.values().forEach(Sidebar::close);
        this.sidebars.clear();
    }

    private void showGameSidebar(Player player) {
        Sidebar sidebar = this.create(player, "Zeit:");
        sidebar.line(GAME_TIME, value(Component.text("00:00", NamedTextColor.YELLOW)));
        this.drawTeams(player, sidebar);
        sidebar.addPlayer(player);
    }

    public void updateTime(int seconds) {
        Component line = value(Component.text(InGameTimer.format(seconds), NamedTextColor.YELLOW));
        this.sidebars.values().forEach(sidebar -> sidebar.line(GAME_TIME, line));
    }

    /**
     * Redraws the team lines (bed destroyed, player died or left).
     */
    public void updateTeams() {
        for (Map.Entry<UUID, Sidebar> entry : this.sidebars.entrySet()) {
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

    // ---------------------------------------------------------------- helper

    // layout: empty, title, value, empty, title, value, ...
    private Sidebar create(Player player, String... titles) {
        Sidebar old = this.sidebars.remove(player.getUniqueId());
        if (old != null) {
            old.close();
        }
        Sidebar sidebar = CrimxPaper.getInstance().getScoreboardLibrary().createSidebar();
        sidebar.title(TITLE);
        for (int i = 0; i < titles.length; i++) {
            sidebar.line(i * 3, Component.empty());
            sidebar.line(i * 3 + 1, Component.text(titles[i], NamedTextColor.WHITE));
        }
        sidebar.line(titles.length * 3, Component.empty());
        this.sidebars.put(player.getUniqueId(), sidebar);
        return sidebar;
    }

    private static Component value(Component value) {
        return Component.text().append(Prefix.BULLET).append(value).build();
    }
}
