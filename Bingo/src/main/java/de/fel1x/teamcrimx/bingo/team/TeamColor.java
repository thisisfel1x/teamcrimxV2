package de.fel1x.teamcrimx.bingo.team;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;

/**
 * The 16 team colors, ordered so that small servers get the most distinct ones.
 */
public enum TeamColor {

    RED("Rot", 0xFF5555, NamedTextColor.RED),
    BLUE("Blau", 0x5577FF, NamedTextColor.BLUE),
    GREEN("Grün", 0x55FF55, NamedTextColor.GREEN),
    YELLOW("Gelb", 0xFFFF55, NamedTextColor.YELLOW),
    ORANGE("Orange", 0xFFAA00, NamedTextColor.GOLD),
    PURPLE("Lila", 0xAA00AA, NamedTextColor.DARK_PURPLE),
    CYAN("Türkis", 0x00AAAA, NamedTextColor.DARK_AQUA),
    PINK("Pink", 0xFF55FF, NamedTextColor.LIGHT_PURPLE),
    AQUA("Hellblau", 0x55FFFF, NamedTextColor.AQUA),
    DARK_GREEN("Dunkelgrün", 0x00AA00, NamedTextColor.DARK_GREEN),
    DARK_RED("Dunkelrot", 0xAA0000, NamedTextColor.DARK_RED),
    DARK_BLUE("Dunkelblau", 0x0000AA, NamedTextColor.DARK_BLUE),
    BROWN("Braun", 0x8B5A2B, NamedTextColor.GOLD),
    WHITE("Weiß", 0xFFFFFF, NamedTextColor.WHITE),
    GRAY("Grau", 0xAAAAAA, NamedTextColor.GRAY),
    BLACK("Schwarz", 0x555555, NamedTextColor.DARK_GRAY);

    private final String displayName;
    private final TextColor textColor;
    private final NamedTextColor namedColor;

    TeamColor(String displayName, int rgb, NamedTextColor namedColor) {
        this.displayName = displayName;
        this.textColor = TextColor.color(rgb);
        this.namedColor = namedColor;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public TextColor getTextColor() {
        return this.textColor;
    }

    /** @return the closest of the 16 chat colors - used where only those are allowed (name tags) */
    public NamedTextColor getNamedColor() {
        return this.namedColor;
    }

    public Color getBukkitColor() {
        return Color.fromRGB(this.textColor.value());
    }
}
