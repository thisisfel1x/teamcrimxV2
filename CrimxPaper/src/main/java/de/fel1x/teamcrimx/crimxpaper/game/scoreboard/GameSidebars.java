package de.fel1x.teamcrimx.crimxpaper.game.scoreboard;

import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.megavex.scoreboardlibrary.api.sidebar.Sidebar;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * One sidebar per player (scoreboard-library) in the network layout:
 * <pre>
 *  » teamcrimxDE «
 *
 *  Titel:
 *  ● Wert
 *
 *  Titel:
 *  ● Wert
 * </pre>
 * Value lines are at {@link #valueLine(int) 2, 5, 8, ...}; single lines are only rewritten when
 * their value changes.
 */
public final class GameSidebars {

    public static final Component TITLE = Component.text()
            .append(Component.text("» ", NamedTextColor.DARK_GRAY))
            .append(Component.text("teamcrimx", NamedTextColor.AQUA))
            .append(Component.text("DE", NamedTextColor.AQUA, TextDecoration.BOLD))
            .append(Component.text(" «", NamedTextColor.DARK_GRAY)).build();

    private final Map<UUID, Sidebar> sidebars = new HashMap<>();

    /** @return line of the value below the n-th title (0 based) */
    public static int valueLine(int title) {
        return title * 3 + 2;
    }

    /** {@code ● value} */
    public static Component value(Component value) {
        return Component.text().append(Prefix.BULLET).append(value).build();
    }

    /** Tab list header ({@link #TITLE}) and footer (name of the game) */
    public static void sendTabList(Player player, String game, TextColor color) {
        player.sendPlayerListHeaderAndFooter(
                Component.text().append(Component.newline()).append(TITLE).append(Component.newline()).build(),
                Component.text().append(Component.newline()).append(Component.text(game, color)).append(Component.newline()).build());
    }

    /**
     * Replaces the sidebar of the player with a new one with the given titles. Lines after the
     * titles are free for the game. Call {@link Sidebar#addPlayer} once the lines are set.
     */
    public Sidebar create(Player player, String... titles) {
        this.remove(player);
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

    public @Nullable Sidebar get(Player player) {
        return this.sidebars.get(player.getUniqueId());
    }

    public Map<UUID, Sidebar> all() {
        return this.sidebars;
    }

    public Collection<Sidebar> values() {
        return this.sidebars.values();
    }

    /** Sets one line on every sidebar */
    public void setLine(int line, Component value) {
        this.sidebars.values().forEach(sidebar -> sidebar.line(line, value));
    }

    public void remove(Player player) {
        Sidebar sidebar = this.sidebars.remove(player.getUniqueId());
        if (sidebar != null) {
            sidebar.close();
        }
    }

    public void closeAll() {
        this.sidebars.values().forEach(Sidebar::close);
        this.sidebars.clear();
    }
}
