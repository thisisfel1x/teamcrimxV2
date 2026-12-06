package de.fel1x.teamcrimx.forceitembattle.scoreboard;

import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.scoreboard.GameSidebars;
import de.fel1x.teamcrimx.crimxpaper.game.scoreboard.TeamTabList;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.FibPlayer;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import de.fel1x.teamcrimx.forceitembattle.team.FibTeam;
import de.fel1x.teamcrimx.forceitembattle.timer.InGameTimer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.megavex.scoreboardlibrary.api.sidebar.Sidebar;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static de.fel1x.teamcrimx.crimxpaper.game.scoreboard.GameSidebars.value;
import static de.fel1x.teamcrimx.crimxpaper.game.scoreboard.GameSidebars.valueLine;

/**
 * Sidebars and tab list teams of ForceItemBattle. During the round the tab list shows the item every team
 * searches; the ranking stays hidden until the results unless {@code scoreboard.show-ranking-ingame} is on.
 */
public final class ScoreboardHandler {

    private static final NamedTextColor GAME_COLOR = NamedTextColor.GOLD;

    // lobby layout
    private static final int LOBBY_SIZE = valueLine(0);
    private static final int LOBBY_DURATION = valueLine(1);
    private static final int LOBBY_PLAYERS = valueLine(2);
    private static final int LOBBY_TEAM = valueLine(3);

    // game layout: remaining time, then own team and its items - or the ranking
    private static final int GAME_TIME = valueLine(0);
    private static final int GAME_TEAM = valueLine(1);
    private static final int GAME_ITEMS = valueLine(2);
    private static final int RANKING_START = 5;
    private static final int MAX_RANKING_TEAMS = 7;

    private final ForceItemBattle plugin;
    private final boolean showRanking;
    private final GameSidebars sidebars = new GameSidebars();
    private final TeamTabList<FibTeam> tabList = new TeamTabList<>();
    private boolean ingame;

    public ScoreboardHandler(ForceItemBattle plugin) {
        this.plugin = plugin;
        this.showRanking = plugin.getConfig().getBoolean("scoreboard.show-ranking-ingame", false);
        for (FibTeam team : plugin.getGame().getTeams()) {
            this.tabList.addTeam(team, team.getShortName(), team.getColor().getNamedColor());
        }
    }

    // ---------------------------------------------------------------- players

    public void handleJoin(Player player) {
        GameSidebars.sendTabList(player, "ForceItemBattle", GAME_COLOR);
        this.tabList.addViewer(player);
        FibPlayer fibPlayer = this.plugin.getGame().get(player);
        this.tabList.setTeam(player, fibPlayer != null && !fibPlayer.isSpectator() ? fibPlayer.getTeam() : null);
        if (this.ingame) {
            this.showGameSidebar(player);
        } else if (!this.plugin.getGamestate().isOver()) {
            this.showLobbySidebar(player);
        }
    }

    public void handleQuit(Player player) {
        this.tabList.removeViewer(player);
        this.sidebars.remove(player);
        this.updatePlayers();
    }

    /**
     * Moves the name of the player into the tab list team of their team.
     */
    public void setTeam(Player player, @Nullable FibTeam team) {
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
        Sidebar sidebar = this.sidebars.create(player, "Größe:", "Spielzeit:", "Spieler:", "Team:");
        FibPlayer fibPlayer = this.plugin.getGame().get(player);
        FibTeam team = fibPlayer != null ? fibPlayer.getTeam() : null;

        sidebar.line(LOBBY_SIZE, value(Component.text(this.plugin.getSize().getName(), NamedTextColor.AQUA)));
        sidebar.line(LOBBY_DURATION, this.durationLine());
        sidebar.line(LOBBY_PLAYERS, this.playersLine());
        sidebar.line(LOBBY_TEAM, value(team != null ? team.getShortName() : Component.text("Kein Team", NamedTextColor.GRAY)));
        sidebar.addPlayer(player);
    }

    public void updatePlayers() {
        if (!this.ingame) {
            this.sidebars.setLine(LOBBY_PLAYERS, this.playersLine());
        }
    }

    /** The leading vote changed or the duration was fixed */
    public void updateDuration() {
        if (!this.ingame) {
            this.sidebars.setLine(LOBBY_DURATION, this.durationLine());
        }
    }

    private Component durationLine() {
        return value(Component.text(this.plugin.getDurationMinutes() + " Minuten", NamedTextColor.GOLD));
    }

    private Component playersLine() {
        return value(Component.text()
                .append(Component.text(this.plugin.getGame().getPlaying().size(), NamedTextColor.GREEN))
                .append(Component.text("/", NamedTextColor.DARK_GRAY))
                .append(Component.text(this.plugin.getSize().getSlots(), NamedTextColor.RED)).build());
    }

    // ---------------------------------------------------------------- game

    public void startGame() {
        this.ingame = true;
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.showGameSidebar(player);
            FibPlayer fibPlayer = this.plugin.getGame().get(player);
            this.tabList.setTeam(player, fibPlayer != null && !fibPlayer.isSpectator() ? fibPlayer.getTeam() : null);
        }
    }

    public void endGame() {
        this.ingame = false;
        this.sidebars.closeAll();
        this.plugin.getGame().getTeams().forEach(team -> this.tabList.setSuffix(team, null));
    }

    private void showGameSidebar(Player player) {
        Sidebar sidebar;
        if (this.showRanking) {
            sidebar = this.sidebars.create(player, "Restzeit:");
            sidebar.line(RANKING_START - 1, Component.text("Teams:", NamedTextColor.WHITE));
            this.drawRanking(player, sidebar);
        } else {
            sidebar = this.sidebars.create(player, "Restzeit:", "Team:", "Items:");
            this.drawOwnTeam(player, sidebar);
        }
        sidebar.line(GAME_TIME, value(Component.text(InGameTimer.format(this.remainingSeconds()), NamedTextColor.YELLOW)));
        sidebar.addPlayer(player);
    }

    private int remainingSeconds() {
        return this.plugin.getTimer() instanceof InGameTimer timer ? timer.getRemaining() : this.plugin.getDurationMinutes() * 60;
    }

    public void updateTime(int seconds) {
        this.sidebars.setLine(GAME_TIME, value(Component.text(InGameTimer.format(seconds), NamedTextColor.YELLOW)));
    }

    /**
     * The team completed an item: tab list suffix and the sidebars that show it.
     */
    public void updateTeam(FibTeam team) {
        if (!this.ingame) {
            return;
        }
        Material current = team.getCurrentItem();
        this.tabList.setSuffix(team, current != null && this.plugin.getGamestate() == Gamestate.INGAME
                ? Component.text().append(Prefix.SEPARATOR).append(Component.translatable(current.translationKey(), NamedTextColor.GOLD)).build()
                : null);

        for (Map.Entry<UUID, Sidebar> entry : this.sidebars.all().entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            if (this.showRanking) {
                this.drawRanking(player, entry.getValue());
            } else {
                FibPlayer fibPlayer = this.plugin.getGame().get(player);
                if (fibPlayer != null && fibPlayer.getTeam() == team) {
                    this.drawOwnTeam(player, entry.getValue());
                }
            }
        }
    }

    private void drawOwnTeam(Player player, Sidebar sidebar) {
        FibPlayer fibPlayer = this.plugin.getGame().get(player);
        FibTeam team = fibPlayer != null && !fibPlayer.isSpectator() ? fibPlayer.getTeam() : null;
        sidebar.line(GAME_TEAM, value(team != null ? team.getShortName() : Component.text("Zuschauer", NamedTextColor.GRAY)));
        sidebar.line(GAME_ITEMS, value(team != null ? Component.text(team.getFoundCount(), NamedTextColor.GREEN)
                : Component.text("-", NamedTextColor.GRAY)));
    }

    // best teams first; the own team is added below if it is not among them
    private void drawRanking(Player player, Sidebar sidebar) {
        List<FibTeam> ranking = this.plugin.getGame().getRanking();
        FibPlayer fibPlayer = this.plugin.getGame().get(player);
        FibTeam own = fibPlayer != null ? fibPlayer.getTeam() : null;

        int line = RANKING_START;
        for (int i = 0; i < Math.min(MAX_RANKING_TEAMS, ranking.size()); i++) {
            sidebar.line(line++, this.rankingLine(ranking.get(i), ranking.get(i) == own));
        }
        if (own != null && ranking.indexOf(own) >= MAX_RANKING_TEAMS) {
            sidebar.line(line++, this.rankingLine(own, true));
        }
        sidebar.line(line++, Component.empty());
        while (line < Sidebar.MAX_LINES) {
            sidebar.line(line++, null);
        }
    }

    private Component rankingLine(FibTeam team, boolean own) {
        return Component.text()
                .append(own ? Component.text("» ", NamedTextColor.DARK_GRAY) : Prefix.BULLET)
                .append(team.getShortName())
                .append(Prefix.SEPARATOR)
                .append(Component.text(team.getFoundCount(), NamedTextColor.GREEN)).build();
    }
}
