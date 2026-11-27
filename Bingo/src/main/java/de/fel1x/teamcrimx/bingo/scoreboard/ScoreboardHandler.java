package de.fel1x.teamcrimx.bingo.scoreboard;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.game.BingoPlayer;
import de.fel1x.teamcrimx.bingo.item.BingoCard;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import de.fel1x.teamcrimx.bingo.timer.InGameTimer;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sidebars, tab list teams and the tab list header (scoreboard-library). Each line is only
 * rewritten when its value changes.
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
            .append(Component.text("Bingo", NamedTextColor.GREEN)).append(Component.newline()).build();

    // lobby layout
    private static final int LOBBY_SIZE = 2;
    private static final int LOBBY_BIOME = 5;
    private static final int LOBBY_PLAYERS = 8;
    private static final int LOBBY_TEAM = 11;

    // game layout: time, then up to MAX_TEAMS team lines, then the own team
    private static final int GAME_TIME = 2;
    private static final int GAME_TEAMS_START = 5;
    private static final int MAX_TEAMS = 7;

    private final Bingo bingo;
    private final Map<UUID, Sidebar> sidebars = new HashMap<>();
    private final TeamManager teamManager;
    private final Map<Integer, ScoreboardTeam> teams = new HashMap<>();
    private boolean ingame;

    public ScoreboardHandler(Bingo bingo) {
        this.bingo = bingo;
        this.teamManager = CrimxPaper.getInstance().getScoreboardLibrary().createTeamManager();

        // the client sorts the tab list by team name
        for (BingoTeam team : bingo.getGame().getTeams()) {
            ScoreboardTeam scoreboardTeam = this.teamManager.createIfAbsent(String.format("%02d_%s", team.getId(), team.getColor().name()));
            TeamDisplay display = scoreboardTeam.defaultDisplay();
            display.prefix(Component.text().append(team.getShortName()).append(Component.text(" | ", NamedTextColor.DARK_GRAY)).build());
            display.playerColor(team.getColor().getNamedColor());
            display.friendlyFire(false);
            this.teams.put(team.getId(), scoreboardTeam);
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
     * Moves the name of the player into the tab list team of their bingo team.
     */
    public void setTeam(Player player, @Nullable BingoTeam team) {
        this.teams.values().forEach(scoreboardTeam -> scoreboardTeam.defaultDisplay().removeEntry(player.getName()));
        if (team != null) {
            this.teams.get(team.getId()).defaultDisplay().addEntry(player.getName());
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
        Sidebar sidebar = this.create(player, "Größe:", "Biom:", "Spieler:", "Team:");
        BingoPlayer bingoPlayer = this.bingo.getPlayer(player);
        BingoTeam team = bingoPlayer != null ? bingoPlayer.getTeam() : null;

        sidebar.line(LOBBY_SIZE, value(Component.text(this.bingo.getSize().getName(), NamedTextColor.AQUA)));
        sidebar.line(LOBBY_BIOME, value(Component.text(this.bingo.getBiomeName(), NamedTextColor.GOLD)));
        sidebar.line(LOBBY_PLAYERS, this.playersLine());
        sidebar.line(LOBBY_TEAM, value(team != null ? team.getShortName() : Component.text("Kein Team", NamedTextColor.GRAY)));
        sidebar.addPlayer(player);
    }

    public void updatePlayers() {
        if (this.ingame) {
            return;
        }
        Component line = this.playersLine();
        this.sidebars.values().forEach(sidebar -> sidebar.line(LOBBY_PLAYERS, line));
    }

    public void updateLobbyInfo() {
        if (this.ingame) {
            return;
        }
        Component biome = value(Component.text(this.bingo.getBiomeName(), NamedTextColor.GOLD));
        this.sidebars.values().forEach(sidebar -> sidebar.line(LOBBY_BIOME, biome));
    }

    private Component playersLine() {
        return value(Component.text()
                .append(Component.text(this.bingo.getGame().getPlayers().size(), NamedTextColor.GREEN))
                .append(Component.text("/", NamedTextColor.DARK_GRAY))
                .append(Component.text(this.bingo.getSize().getSlots(), NamedTextColor.RED)).build());
    }

    // ---------------------------------------------------------------- game

    public void startGame() {
        this.ingame = true;
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.showGameSidebar(player);
            BingoPlayer bingoPlayer = this.bingo.getPlayer(player);
            this.setTeam(player, bingoPlayer != null ? bingoPlayer.getTeam() : null);
        }
    }

    public void endGame() {
        this.sidebars.values().forEach(Sidebar::close);
        this.sidebars.clear();
    }

    private void showGameSidebar(Player player) {
        Sidebar sidebar = this.create(player, "Zeit:");
        sidebar.line(GAME_TIME, value(Component.text("00:00", NamedTextColor.YELLOW)));
        sidebar.line(GAME_TEAMS_START - 1, Component.text("Teams:", NamedTextColor.WHITE));
        this.drawTeams(player, sidebar);
        sidebar.addPlayer(player);
    }

    public void updateTime(int seconds) {
        Component line = value(Component.text(InGameTimer.format(seconds), NamedTextColor.YELLOW));
        this.sidebars.values().forEach(sidebar -> sidebar.line(GAME_TIME, line));
    }

    public void updateTeams() {
        for (Map.Entry<UUID, Sidebar> entry : this.sidebars.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                this.drawTeams(player, entry.getValue());
            }
        }
    }

    // best teams first; the own team is added below if it is not among them
    private void drawTeams(Player player, Sidebar sidebar) {
        List<BingoTeam> ranking = this.bingo.getGame().getRanking();
        BingoPlayer bingoPlayer = this.bingo.getPlayer(player);
        BingoTeam own = bingoPlayer != null ? bingoPlayer.getTeam() : null;

        int line = GAME_TEAMS_START;
        for (int i = 0; i < Math.min(MAX_TEAMS, ranking.size()); i++) {
            sidebar.line(line++, this.teamLine(ranking.get(i), ranking.get(i) == own));
        }
        if (own != null && ranking.indexOf(own) >= MAX_TEAMS) {
            sidebar.line(line++, this.teamLine(own, true));
        }
        sidebar.line(line++, Component.empty());
        while (line < Sidebar.MAX_LINES) {
            sidebar.line(line++, null);
        }
    }

    private Component teamLine(BingoTeam team, boolean own) {
        return Component.text()
                .append(own ? Component.text("» ", NamedTextColor.DARK_GRAY) : Prefix.BULLET)
                .append(team.getShortName())
                .append(Prefix.SEPARATOR)
                .append(Component.text(team.getFoundCount(), NamedTextColor.GREEN))
                .append(Component.text("/" + BingoCard.SIZE, NamedTextColor.GRAY)).build();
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
