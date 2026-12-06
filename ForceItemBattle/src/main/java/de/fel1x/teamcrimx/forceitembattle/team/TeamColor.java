package de.fel1x.teamcrimx.forceitembattle.team;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;

/**
 * The 18 team colors of ForceItemBattle, ordered so that small servers get the most distinct ones.
 */
public enum TeamColor {

    RED("Rot", 0xFF5555, NamedTextColor.RED),
    BLUE("Blau", 0x55AAFF, NamedTextColor.BLUE),
    GREEN("Grün", 0x55FF55, NamedTextColor.GREEN),
    YELLOW("Gelb", 0xFFFF55, NamedTextColor.YELLOW),
    ORANGE("Orange", 0xFFAA00, NamedTextColor.GOLD),
    AQUA("Hellblau", 0x55FFFF, NamedTextColor.AQUA),
    PINK("Pink", 0xFF55FF, NamedTextColor.LIGHT_PURPLE),
    PURPLE("Lila", 0xAA00AA, NamedTextColor.DARK_PURPLE),
    CYAN("Türkis", 0x00AAAA, NamedTextColor.DARK_AQUA),
    GRAY("Grau", 0xAAAAAA, NamedTextColor.GRAY),
    CRIMSON("Karmin", 0xF44336, NamedTextColor.DARK_RED),
    ROYAL_BLUE("Royalblau", 0x2196F3, NamedTextColor.DARK_BLUE),
    MAGENTA("Magenta", 0xE91E63, NamedTextColor.LIGHT_PURPLE),
    VIOLET("Violett", 0x9C27B0, NamedTextColor.DARK_PURPLE),
    MINT("Mint", 0x00E676, NamedTextColor.DARK_GREEN),
    AMBER("Bernstein", 0xFF9100, NamedTextColor.GOLD),
    LIME("Limette", 0xCDDC39, NamedTextColor.YELLOW),
    SLATE("Schiefer", 0x607D8B, NamedTextColor.DARK_GRAY);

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
