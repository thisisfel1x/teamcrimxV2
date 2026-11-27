package de.fel1x.teamcrimx.bedwars.game;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

/**
 * The 16 team colors with everything that is colored per team: chat, leather armor, wool and glass.
 */
public enum TeamColor {

    RED("Rot", 0xFF5555, NamedTextColor.RED, DyeColor.RED),
    BLUE("Blau", 0x5555FF, NamedTextColor.BLUE, DyeColor.BLUE),
    GREEN("Grün", 0x55FF55, NamedTextColor.GREEN, DyeColor.LIME),
    YELLOW("Gelb", 0xFFFF55, NamedTextColor.YELLOW, DyeColor.YELLOW),
    AQUA("Türkis", 0x55FFFF, NamedTextColor.AQUA, DyeColor.CYAN),
    ORANGE("Orange", 0xFFAA00, NamedTextColor.GOLD, DyeColor.ORANGE),
    PINK("Pink", 0xFF55FF, NamedTextColor.LIGHT_PURPLE, DyeColor.PINK),
    WHITE("Weiß", 0xFFFFFF, NamedTextColor.WHITE, DyeColor.WHITE),
    GRAY("Grau", 0xAAAAAA, NamedTextColor.GRAY, DyeColor.LIGHT_GRAY),
    DARK_GRAY("Dunkelgrau", 0x555555, NamedTextColor.DARK_GRAY, DyeColor.GRAY),
    PURPLE("Lila", 0xAA00AA, NamedTextColor.DARK_PURPLE, DyeColor.PURPLE),
    DARK_GREEN("Dunkelgrün", 0x00AA00, NamedTextColor.DARK_GREEN, DyeColor.GREEN),
    LIGHT_BLUE("Hellblau", 0x77AAFF, NamedTextColor.BLUE, DyeColor.LIGHT_BLUE),
    BROWN("Braun", 0x8B5A2B, NamedTextColor.GOLD, DyeColor.BROWN),
    BLACK("Schwarz", 0x1E1E1E, NamedTextColor.BLACK, DyeColor.BLACK),
    GOLD("Gold", 0xFFD700, NamedTextColor.GOLD, DyeColor.MAGENTA);

    private final String displayName;
    private final TextColor textColor;
    private final NamedTextColor namedColor;
    private final DyeColor dyeColor;

    TeamColor(String displayName, int rgb, NamedTextColor namedColor, DyeColor dyeColor) {
        this.displayName = displayName;
        this.textColor = TextColor.color(rgb);
        this.namedColor = namedColor;
        this.dyeColor = dyeColor;
    }

    public static @Nullable TeamColor byName(@Nullable String name) {
        for (TeamColor color : values()) {
            if (color.name().equalsIgnoreCase(name) || color.displayName.equalsIgnoreCase(name)) {
                return color;
            }
        }
        return null;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    /** Chat color; black is shown dark gray in chat so it stays readable */
    public TextColor getTextColor() {
        return this == BLACK ? NamedTextColor.DARK_GRAY : this.textColor;
    }

    public NamedTextColor getNamedColor() {
        return this == BLACK ? NamedTextColor.DARK_GRAY : this.namedColor;
    }

    public DyeColor getDyeColor() {
        return this.dyeColor;
    }

    /** Leather armor color */
    public Color getArmorColor() {
        return Color.fromRGB(this.textColor.value());
    }

    public Material getWool() {
        return Material.valueOf(this.dyeColor.name() + "_WOOL");
    }

    public Material getGlass() {
        return Material.valueOf(this.dyeColor.name() + "_STAINED_GLASS");
    }
}
