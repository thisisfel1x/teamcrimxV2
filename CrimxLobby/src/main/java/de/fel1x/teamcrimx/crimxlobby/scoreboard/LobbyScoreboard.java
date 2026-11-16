package de.fel1x.teamcrimx.crimxlobby.scoreboard;

import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.player.LobbyPlayer;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.megavex.scoreboardlibrary.api.sidebar.Sidebar;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Packet based sidebar of the lobby (scoreboard-library). Every player has their own sidebar
 * which is only touched when one of the displayed values actually changes.
 */
public final class LobbyScoreboard {

    private static final Component TITLE = Component.text()
            .append(Component.text("» ", NamedTextColor.DARK_GRAY))
            .append(Component.text("teamcrimx", NamedTextColor.AQUA))
            .append(Component.text("DE", NamedTextColor.AQUA, TextDecoration.BOLD))
            .append(Component.text(" «", NamedTextColor.DARK_GRAY)).build();

    private static final int LINE_COINS = 2;
    private static final int LINE_PLAYTIME = 5;
    private static final int LINE_CLAN = 8;
    private static final int LINE_FRIENDS = 11;

    private final Map<UUID, Sidebar> sidebars = new HashMap<>();

    public void show(Player player, LobbyPlayer lobbyPlayer) {
        this.hide(player);

        Sidebar sidebar = CrimxPaper.getInstance().getScoreboardLibrary().createSidebar();
        sidebar.title(TITLE);
        sidebar.line(0, Component.empty());
        sidebar.line(1, Component.text("Coins:", NamedTextColor.WHITE));
        sidebar.line(3, Component.empty());
        sidebar.line(4, Component.text("Spielzeit:", NamedTextColor.WHITE));
        sidebar.line(6, Component.empty());
        sidebar.line(7, Component.text("Clan:", NamedTextColor.WHITE));
        sidebar.line(9, Component.empty());
        sidebar.line(10, Component.text("Freunde:", NamedTextColor.WHITE));
        sidebar.line(12, Component.empty());

        this.sidebars.put(player.getUniqueId(), sidebar);
        this.update(player, lobbyPlayer);
        sidebar.addPlayer(player);
    }

    public void hide(Player player) {
        Sidebar sidebar = this.sidebars.remove(player.getUniqueId());
        if (sidebar != null) {
            sidebar.close();
        }
    }

    public void closeAll() {
        this.sidebars.values().forEach(Sidebar::close);
        this.sidebars.clear();
    }

    /**
     * Writes all values of the player to the sidebar.
     */
    public void update(Player player, LobbyPlayer lobbyPlayer) {
        this.updateCoins(player, lobbyPlayer.getCoins());
        this.updateFriends(player, lobbyPlayer.getOnlineFriends(), lobbyPlayer.getFriends().size());

        Sidebar sidebar = this.sidebars.get(player.getUniqueId());
        if (sidebar == null) {
            return;
        }
        sidebar.line(LINE_PLAYTIME, value(Component.text(
                lobbyPlayer.isLoaded() ? formatPlaytime(lobbyPlayer.getOnlineTime()) : "Lädt...", NamedTextColor.GOLD)));
        sidebar.line(LINE_CLAN, value(Component.text(
                lobbyPlayer.getClanLine() != null ? lobbyPlayer.getClanLine() : "Kein Clan", NamedTextColor.AQUA)));
    }

    public void updateCoins(Player player, int coins) {
        Sidebar sidebar = this.sidebars.get(player.getUniqueId());
        if (sidebar != null) {
            sidebar.line(LINE_COINS, value(Component.text(coins + " Coins", NamedTextColor.YELLOW)));
        }
    }

    public void updateFriends(Player player, int online, int total) {
        Sidebar sidebar = this.sidebars.get(player.getUniqueId());
        if (sidebar != null) {
            sidebar.line(LINE_FRIENDS, value(Component.text()
                    .append(Component.text(online, NamedTextColor.GREEN))
                    .append(Component.text("/", NamedTextColor.DARK_GRAY))
                    .append(Component.text(total, NamedTextColor.GRAY)).build()));
        }
    }

    public void updateClan(Player player, String clanLine) {
        Sidebar sidebar = this.sidebars.get(player.getUniqueId());
        if (sidebar != null) {
            sidebar.line(LINE_CLAN, value(Component.text(clanLine != null ? clanLine : "Kein Clan", NamedTextColor.AQUA)));
        }
    }

    private static Component value(Component value) {
        return Component.text().append(Prefix.BULLET).append(value).build();
    }

    private static String formatPlaytime(long millis) {
        long minutes = millis / 60_000;
        if (minutes < 1) {
            return "Keine Daten";
        }
        if (minutes < 60) {
            return minutes == 1 ? "1 Minute" : minutes + " Minuten";
        }
        long hours = minutes / 60;
        return hours == 1 ? "1 Stunde" : hours + " Stunden";
    }
}
