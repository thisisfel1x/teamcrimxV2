package de.fel1x.teamcrimx.mlgwars.scoreboard;

import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.objects.GameMap;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.objects.MlgWarsTeam;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.megavex.scoreboardlibrary.api.sidebar.Sidebar;
import net.megavex.scoreboardlibrary.api.team.ScoreboardTeam;
import net.megavex.scoreboardlibrary.api.team.TeamDisplay;
import net.megavex.scoreboardlibrary.api.team.TeamManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Packet based sidebars and tab list teams (scoreboard-library). Every player owns one sidebar;
 * single lines are only rewritten when their value changes.
 */
public class ScoreboardHandler {

    private static final Component TITLE = Component.text()
            .append(Component.text("» ", NamedTextColor.DARK_GRAY))
            .append(Component.text("teamcrimx", NamedTextColor.AQUA))
            .append(Component.text("DE", NamedTextColor.AQUA, TextDecoration.BOLD))
            .append(Component.text(" «", NamedTextColor.DARK_GRAY)).build();
    private static final TextColor MODE_COLOR = TextColor.color(0x5035F4);

    private static final int LINE_MAP = 2;
    private static final int LOBBY_LINE_KIT = 5;
    private static final int LOBBY_LINE_MODE = 8;
    private static final int INGAME_LINE_KILLS = 5;
    private static final int INGAME_LINE_PLAYERS = 8;
    private static final int INGAME_LINE_KIT = 11;

    private final MlgWars mlgWars;
    private final Map<UUID, Board> boards = new HashMap<>();
    private @Nullable TeamManager teamManager;
    /** team id -> display for the members of that team */
    private Map<Integer, TeamDisplay> ownDisplays = Map.of();

    public ScoreboardHandler(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    private record Board(Sidebar sidebar, boolean ingame) {
    }

    // ---------------------------------------------------------------- sidebars

    public void setLobbyScoreboard(Player player) {
        Sidebar sidebar = this.create(player, false, "Map:", "Kit:", "Modus:");
        sidebar.line(LINE_MAP, this.mapLine());
        sidebar.line(LOBBY_LINE_KIT, this.kitLine(player));
        sidebar.line(LOBBY_LINE_MODE, this.modeLine());
        sidebar.addPlayer(player);
    }

    public void setIngameScoreboard(Player player) {
        Sidebar sidebar = this.create(player, true, "Map:", "Kills:", "Spieler:", "Kit:");
        sidebar.line(LINE_MAP, this.mapLine());
        sidebar.line(INGAME_LINE_KILLS, this.killsLine(player));
        sidebar.line(INGAME_LINE_PLAYERS, this.playersLine());
        sidebar.line(INGAME_LINE_KIT, this.kitLine(player));
        sidebar.addPlayer(player);
    }

    // layout: empty, title, value, empty, title, value, ...
    private Sidebar create(Player player, boolean ingame, String... titles) {
        this.remove(player);
        Sidebar sidebar = CrimxPaper.getInstance().getScoreboardLibrary().createSidebar();
        sidebar.title(TITLE);
        for (int i = 0; i < titles.length; i++) {
            sidebar.line(i * 3, Component.empty());
            sidebar.line(i * 3 + 1, Component.text(titles[i], NamedTextColor.WHITE));
        }
        sidebar.line(titles.length * 3, Component.empty());
        this.boards.put(player.getUniqueId(), new Board(sidebar, ingame));
        return sidebar;
    }

    public void remove(Player player) {
        Board board = this.boards.remove(player.getUniqueId());
        if (board != null) {
            board.sidebar().close();
        }
    }

    public void closeAll() {
        this.boards.values().forEach(board -> board.sidebar().close());
        this.boards.clear();
        this.stopTeams();
    }

    public void updateMap() {
        Component line = this.mapLine();
        this.boards.values().forEach(board -> board.sidebar().line(LINE_MAP, line));
    }

    public void updateMode() {
        Component line = this.modeLine();
        this.boards.values().stream().filter(board -> !board.ingame())
                .forEach(board -> board.sidebar().line(LOBBY_LINE_MODE, line));
    }

    public void updatePlayers() {
        Component line = this.playersLine();
        this.boards.values().stream().filter(Board::ingame)
                .forEach(board -> board.sidebar().line(INGAME_LINE_PLAYERS, line));
    }

    public void updateKit(Player player) {
        Board board = this.boards.get(player.getUniqueId());
        if (board != null) {
            board.sidebar().line(board.ingame() ? INGAME_LINE_KIT : LOBBY_LINE_KIT, this.kitLine(player));
        }
    }

    public void updateKills(Player player) {
        Board board = this.boards.get(player.getUniqueId());
        if (board != null && board.ingame()) {
            board.sidebar().line(INGAME_LINE_KILLS, this.killsLine(player));
        }
    }

    private Component mapLine() {
        GameMap map = this.mlgWars.getMapManager().getSelectedMap();
        return value(Component.text(map != null ? map.name() : "Keine Map", NamedTextColor.YELLOW));
    }

    private Component modeLine() {
        return value(Component.text(this.mlgWars.getGameType().getGameTypeName(), MODE_COLOR));
    }

    private Component playersLine() {
        return value(Component.text(this.mlgWars.getData().getPlayers().size(), NamedTextColor.RED));
    }

    private Component killsLine(Player player) {
        GamePlayer gamePlayer = this.mlgWars.getData().getGamePlayers().get(player.getUniqueId());
        return value(Component.text(gamePlayer != null ? gamePlayer.getGameKills() : 0, NamedTextColor.AQUA));
    }

    private Component kitLine(Player player) {
        GamePlayer gamePlayer = this.mlgWars.getData().getGamePlayers().get(player.getUniqueId());
        return gamePlayer != null ? gamePlayer.getSelectedInventoryKit().getScoreboardName()
                : value(Component.text("-", NamedTextColor.GRAY));
    }

    private static Component value(Component value) {
        return Component.text().append(Prefix.BULLET).append(value).build();
    }

    // ---------------------------------------------------------------- tab list teams

    /**
     * Shows the team of every player in the tab list and above their head ({@code T3 | Name}).
     * Each viewer sees their own team in the team color, all others in white.
     */
    public void startTeams() {
        this.stopTeams();
        TeamManager manager = CrimxPaper.getInstance().getScoreboardLibrary().createTeamManager();
        this.teamManager = manager;

        Map<Integer, TeamDisplay> ownDisplays = new HashMap<>();
        for (MlgWarsTeam team : this.mlgWars.getData().getGameTeams().values()) {
            ScoreboardTeam scoreboardTeam = manager.createIfAbsent("mlg" + team.getId());
            Component label = Component.text("T" + team.getTeamId() + " | ");

            TeamDisplay other = scoreboardTeam.defaultDisplay();
            other.prefix(label.color(NamedTextColor.WHITE));
            other.playerColor(NamedTextColor.WHITE);
            other.friendlyFire(false);

            TeamDisplay own = scoreboardTeam.createDisplay();
            own.prefix(label.color(team.getColor()));
            own.playerColor(NamedTextColor.GREEN);
            own.friendlyFire(false);

            for (Player member : team.getTeamPlayers()) {
                other.addEntry(member.getName());
                own.addEntry(member.getName());
            }
            ownDisplays.put(team.getId(), own);
        }

        this.ownDisplays = ownDisplays;
        Bukkit.getOnlinePlayers().forEach(this::addTeamViewer);
    }

    /**
     * Lets a player (also one who joined later as spectator) see the team prefixes.
     */
    public void addTeamViewer(Player viewer) {
        TeamManager manager = this.teamManager;
        if (manager == null) {
            return;
        }
        GamePlayer gamePlayer = this.mlgWars.getData().getGamePlayers().get(viewer.getUniqueId());
        int ownTeam = gamePlayer != null ? gamePlayer.getPlayerMlgWarsTeamId() : -1;

        manager.removePlayer(viewer);
        manager.addPlayer(viewer, team -> {
            TeamDisplay own = this.ownDisplays.get(ownTeam);
            return own != null && own.team() == team ? own : team.defaultDisplay();
        });
    }

    public void removeTeamViewer(Player viewer) {
        if (this.teamManager != null) {
            this.teamManager.removePlayer(viewer);
        }
    }

    public void stopTeams() {
        if (this.teamManager != null) {
            this.teamManager.close();
            this.teamManager = null;
        }
        this.ownDisplays = Map.of();
    }
}
