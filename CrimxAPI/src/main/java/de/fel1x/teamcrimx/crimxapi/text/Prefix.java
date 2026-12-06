package de.fel1x.teamcrimx.crimxapi.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * All chat prefixes of the network. Every prefix has the same shape:
 * <pre>{@code Name ● message}</pre>
 * a colored name followed by a dark gray round dot.
 */
public final class Prefix {

    public static final String DOT = "●";

    /** {@code " ● "} - separates the prefix from the message */
    public static final Component SEPARATOR = Component.text(" " + DOT + " ", NamedTextColor.DARK_GRAY)
            .decoration(TextDecoration.BOLD, false)
            .decoration(TextDecoration.ITALIC, false);

    /** {@code "● "} - used in front of item names and list entries */
    public static final Component BULLET = Component.text(DOT + " ", NamedTextColor.DARK_GRAY)
            .decoration(TextDecoration.BOLD, false)
            .decoration(TextDecoration.ITALIC, false);

    public static final Component NETWORK = of(Component.text("teamcrimx", NamedTextColor.AQUA)
            .append(Component.text("DE", NamedTextColor.AQUA, TextDecoration.BOLD)));
    public static final Component COINS = of("Coins", NamedTextColor.GOLD);
    public static final Component FRIENDS = of("Freunde", NamedTextColor.GREEN);
    public static final Component PARTY = of("Party", NamedTextColor.LIGHT_PURPLE);
    public static final Component CLAN = of("Clan", NamedTextColor.DARK_RED);
    public static final Component GADGETS = of("Gadgets", TextColor.color(0x1358F4));
    public static final Component LOBBY = of("Lobby", NamedTextColor.AQUA);
    public static final Component MLGWARS = of("MlgWars", NamedTextColor.YELLOW);
    public static final Component BINGO = of("Bingo", NamedTextColor.GREEN);
    public static final Component BEDWARS = of("BedWars", NamedTextColor.RED);
    public static final Component FORCE_ITEM_BATTLE = of("ForceItemBattle", TextColor.color(0xF9A03F));
    public static final Component KEKSTURM = of("Keksturm", TextColor.color(0xC68642));
    public static final Component JOIN_ME = of("JoinMe", NamedTextColor.LIGHT_PURPLE);
    public static final Component NICK = of("Nick", NamedTextColor.DARK_PURPLE);

    private Prefix() {
    }

    public static Component of(String name, TextColor color) {
        return of(Component.text(name, color));
    }

    public static Component of(Component name) {
        return Component.text().decoration(TextDecoration.ITALIC, false)
                .append(name).append(SEPARATOR).build();
    }
}
