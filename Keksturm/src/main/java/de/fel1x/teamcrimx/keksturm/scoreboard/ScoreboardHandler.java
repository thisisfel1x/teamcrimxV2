package de.fel1x.teamcrimx.keksturm.scoreboard;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.scoreboard.GameSidebars;
import de.fel1x.teamcrimx.crimxpaper.game.scoreboard.TeamTabList;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.game.TeamColor;
import de.fel1x.teamcrimx.keksturm.timer.InGameTimer;
import de.fel1x.teamcrimx.keksturm.tower.Tower;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.megavex.scoreboardlibrary.api.sidebar.Sidebar;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;

import static de.fel1x.teamcrimx.crimxpaper.game.scoreboard.GameSidebars.value;
import static de.fel1x.teamcrimx.crimxpaper.game.scoreboard.GameSidebars.valueLine;

/**
 * Sidebars, tab list teams and the tab list header. During the round the sidebar shows the remaining
 * time, the own cookies and the towers: the own one always, the others only with the upgrade "Spion".
 */
public final class ScoreboardHandler {

    /** the own tower is shown red this long after the guard saw an enemy */
    private static final long ATTACK_MILLIS = 4_000;
    private static final TextColor WARNING = TextColor.color(0xFFAA00);

    // lobby layout
    private static final int LOBBY_MAP = valueLine(0);
    private static final int LOBBY_VARIANT = valueLine(1);
    private static final int LOBBY_PLAYERS = valueLine(2);
    private static final int LOBBY_TEAM = valueLine(3);

    // game layout: time and cookies, then the towers
    private static final int GAME_TIME = valueLine(0);
    private static final int GAME_COOKIES = valueLine(1);
    private static final int GAME_TOWERS_TITLE = 7;
    private static final int GAME_TOWERS_START = 8;

    private final KtMatch match;
    private final KtGame game;
    private final GameSidebars sidebars = new GameSidebars();
    private final TeamTabList<TeamColor> tabList = new TeamTabList<>();
    private boolean ingame;

    public ScoreboardHandler(KtMatch match, KtGame game) {
        this.match = match;
        this.game = game;
        for (KtTeam team : game.getTeams()) {
            this.tabList.addTeam(team.getColor(), team.getShortName(), team.getColor().getNamedColor());
        }
    }

    // ---------------------------------------------------------------- players

    public void handleJoin(Player player) {
        GameSidebars.sendTabList(player, "Keksturm", CookieItems.COOKIE_COLOR);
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
    public void setTeam(Player player, @Nullable KtTeam team) {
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
        Sidebar sidebar = this.sidebars.create(player, "Map:", "Variante:", "Spieler:", "Team:");
        KtPlayer ktPlayer = this.game.get(player);
        KtTeam team = ktPlayer != null ? ktPlayer.getTeam() : null;

        sidebar.line(LOBBY_MAP, value(Component.text(this.game.getArena().getName(), NamedTextColor.GOLD)));
        sidebar.line(LOBBY_VARIANT, value(Component.text(this.game.getArena().getVariant().getName(), NamedTextColor.AQUA)));
        sidebar.line(LOBBY_PLAYERS, this.playersLine());
        sidebar.line(LOBBY_TEAM, value(team != null ? team.getShortName() : Component.text("Kein Team", NamedTextColor.GRAY)));
        sidebar.addPlayer(player);
    }

    public void updateMap() {
        if (!this.ingame) {
            this.sidebars.setLine(LOBBY_MAP, value(Component.text(this.game.getArena().getName(), NamedTextColor.GOLD)));
        }
    }

    public void updatePlayers() {
        if (!this.ingame) {
            this.sidebars.setLine(LOBBY_PLAYERS, this.playersLine());
        }
    }

    private Component playersLine() {
        return value(Component.text()
                .append(Component.text(this.game.getLobbyCount(), NamedTextColor.GREEN))
                .append(Component.text("/", NamedTextColor.DARK_GRAY))
                .append(Component.text(this.game.getArena().getVariant().getSlots(), NamedTextColor.RED)).build());
    }

    // ---------------------------------------------------------------- game

    public void startGame() {
        this.ingame = true;
        for (Player player : this.match.members()) {
            this.showGameSidebar(player);
            KtPlayer ktPlayer = this.game.get(player);
            this.setTeam(player, ktPlayer != null && !ktPlayer.isSpectator() ? ktPlayer.getTeam() : null);
        }
    }

    public void endGame() {
        this.sidebars.closeAll();
    }

    private void showGameSidebar(Player player) {
        Sidebar sidebar = this.sidebars.create(player, "Restzeit:", "Cookies:");
        this.draw(player, sidebar, this.match.getRemainingSeconds());
        sidebar.addPlayer(player);
    }

    /**
     * Redraws every sidebar; called once per second during the round.
     */
    public void update(int remainingSeconds) {
        for (Map.Entry<UUID, Sidebar> entry : this.sidebars.all().entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                this.draw(player, entry.getValue(), remainingSeconds);
            }
        }
    }

    private void draw(Player player, Sidebar sidebar, int remainingSeconds) {
        KtTeam own = this.game.getTeam(player);
        sidebar.line(GAME_TIME, value(Component.text(InGameTimer.format(remainingSeconds), NamedTextColor.YELLOW)));
        if (own != null) {
            sidebar.line(GAME_COOKIES, value(Component.text()
                    .append(Component.text(CookieItems.countCookies(player), CookieItems.COOKIE_COLOR))
                    .append(Component.text(" (Konto " + own.getAccount() + ")", NamedTextColor.GRAY)).build()));
        } else {
            sidebar.line(GAME_COOKIES, value(Component.text("-", NamedTextColor.GRAY)));
        }

        sidebar.line(GAME_TOWERS_TITLE, Component.text("Türme:", NamedTextColor.WHITE));
        boolean spy = own != null && own.has(Upgrade.SPY);
        int line = GAME_TOWERS_START;
        for (KtTeam team : this.game.getActiveTeams()) {
            if (line >= Sidebar.MAX_LINES - 1) {
                break;
            }
            sidebar.line(line++, this.towerLine(team, team == own, team == own || spy || own == null));
        }
        sidebar.line(line++, Component.empty());
        while (line < Sidebar.MAX_LINES) {
            sidebar.line(line++, null);
        }
    }

    private Component towerLine(KtTeam team, boolean own, boolean visible) {
        Tower tower = team.getTower();
        Component percent;
        if (tower == null || !visible) {
            percent = Component.text("?", NamedTextColor.DARK_GRAY);
        } else {
            int value = tower.getPercent();
            TextColor color;
            if (own) {
                boolean attacked = System.currentTimeMillis() - tower.getLastAttack() < ATTACK_MILLIS;
                color = attacked ? NamedTextColor.RED : NamedTextColor.GREEN;
            } else {
                color = value >= 90 ? NamedTextColor.RED : value >= 80 ? WARNING : NamedTextColor.WHITE;
            }
            percent = Component.text(value + "%", color);
        }
        return Component.text()
                .append(own ? Component.text("» ", NamedTextColor.DARK_GRAY) : Component.text("  "))
                .append(team.getShortName())
                .append(Prefix.SEPARATOR)
                .append(percent).build();
    }
}
