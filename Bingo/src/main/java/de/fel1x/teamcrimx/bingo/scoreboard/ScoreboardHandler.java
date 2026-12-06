package de.fel1x.teamcrimx.bingo.scoreboard;

import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.game.BingoPlayer;
import de.fel1x.teamcrimx.bingo.item.BingoCard;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import de.fel1x.teamcrimx.bingo.timer.InGameTimer;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.scoreboard.GameSidebars;
import de.fel1x.teamcrimx.crimxpaper.game.scoreboard.TeamTabList;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.megavex.scoreboardlibrary.api.sidebar.Sidebar;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static de.fel1x.teamcrimx.crimxpaper.game.scoreboard.GameSidebars.value;
import static de.fel1x.teamcrimx.crimxpaper.game.scoreboard.GameSidebars.valueLine;

/**
 * Sidebars and tab list teams of Bingo.
 */
public final class ScoreboardHandler {

    // lobby layout
    private static final int LOBBY_SIZE = valueLine(0);
    private static final int LOBBY_BIOME = valueLine(1);
    private static final int LOBBY_PLAYERS = valueLine(2);
    private static final int LOBBY_TEAM = valueLine(3);

    // game layout: time, then up to MAX_TEAMS team lines, then the own team
    private static final int GAME_TIME = valueLine(0);
    private static final int GAME_TEAMS_START = 5;
    private static final int MAX_TEAMS = 7;

    private final BingoMatch match;
    private final GameSidebars sidebars = new GameSidebars();
    private final TeamTabList<BingoTeam> tabList = new TeamTabList<>();
    private boolean ingame;

    public ScoreboardHandler(BingoMatch match) {
        this.match = match;
        for (BingoTeam team : match.getGame().getTeams()) {
            this.tabList.addTeam(team, team.getShortName(), team.getColor().getNamedColor());
        }
    }

    // ---------------------------------------------------------------- players

    public void handleJoin(Player player) {
        GameSidebars.sendTabList(player, "Bingo", NamedTextColor.GREEN);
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
     * Moves the name of the player into the tab list team of their bingo team.
     */
    public void setTeam(Player player, @Nullable BingoTeam team) {
        this.tabList.setTeam(player, team);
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
        Sidebar sidebar = this.sidebars.create(player, "Größe:", "Biom:", "Spieler:", "Team:");
        BingoPlayer bingoPlayer = this.match.getPlayer(player);
        BingoTeam team = bingoPlayer != null ? bingoPlayer.getTeam() : null;

        sidebar.line(LOBBY_SIZE, value(Component.text(this.match.getSize().getName(), NamedTextColor.AQUA)));
        sidebar.line(LOBBY_BIOME, value(Component.text(this.match.getBiomeName(), NamedTextColor.GOLD)));
        sidebar.line(LOBBY_PLAYERS, this.playersLine());
        sidebar.line(LOBBY_TEAM, value(team != null ? team.getShortName() : Component.text("Kein Team", NamedTextColor.GRAY)));
        sidebar.addPlayer(player);
    }

    public void updatePlayers() {
        if (!this.ingame) {
            this.sidebars.setLine(LOBBY_PLAYERS, this.playersLine());
        }
    }

    public void updateLobbyInfo() {
        if (!this.ingame) {
            this.sidebars.setLine(LOBBY_BIOME, value(Component.text(this.match.getBiomeName(), NamedTextColor.GOLD)));
        }
    }

    private Component playersLine() {
        return value(Component.text()
                .append(Component.text(this.match.getGame().getPlayers().size(), NamedTextColor.GREEN))
                .append(Component.text("/", NamedTextColor.DARK_GRAY))
                .append(Component.text(this.match.getSize().getSlots(), NamedTextColor.RED)).build());
    }

    // ---------------------------------------------------------------- game

    public void startGame() {
        this.ingame = true;
        for (Player player : this.match.members()) {
            this.showGameSidebar(player);
            BingoPlayer bingoPlayer = this.match.getPlayer(player);
            this.setTeam(player, bingoPlayer != null ? bingoPlayer.getTeam() : null);
        }
    }

    public void endGame() {
        this.sidebars.closeAll();
    }

    private void showGameSidebar(Player player) {
        Sidebar sidebar = this.sidebars.create(player, "Zeit:");
        sidebar.line(GAME_TIME, value(Component.text("00:00", NamedTextColor.YELLOW)));
        sidebar.line(GAME_TEAMS_START - 1, Component.text("Teams:", NamedTextColor.WHITE));
        this.drawTeams(player, sidebar);
        sidebar.addPlayer(player);
    }

    public void updateTime(int seconds) {
        this.sidebars.setLine(GAME_TIME, value(Component.text(InGameTimer.format(seconds), NamedTextColor.YELLOW)));
    }

    public void updateTeams() {
        for (Map.Entry<UUID, Sidebar> entry : this.sidebars.all().entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                this.drawTeams(player, entry.getValue());
            }
        }
    }

    // best teams first; the own team is added below if it is not among them
    private void drawTeams(Player player, Sidebar sidebar) {
        List<BingoTeam> ranking = this.match.getGame().getRanking();
        BingoPlayer bingoPlayer = this.match.getPlayer(player);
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
}
