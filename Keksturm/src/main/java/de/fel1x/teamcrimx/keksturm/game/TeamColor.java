package de.fel1x.teamcrimx.keksturm.game;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

/**
 * The team colors with everything that is colored per team: chat, leather armor, wool and glass.
 */
public enum TeamColor {

    RED("Rot", 0xFF5555, NamedTextColor.RED, DyeColor.RED),
    BLUE("Blau", 0x5555FF, NamedTextColor.BLUE, DyeColor.BLUE),
    GREEN("Grün", 0x55FF55, NamedTextColor.GREEN, DyeColor.LIME),
    YELLOW("Gelb", 0xFFFF55, NamedTextColor.YELLOW, DyeColor.YELLOW),
    AQUA("Türkis", 0x55FFFF, NamedTextColor.AQUA, DyeColor.CYAN),
    ORANGE("Orange", 0xFFAA00, NamedTextColor.GOLD, DyeColor.ORANGE);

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

    public TextColor getTextColor() {
        return this.textColor;
    }

    public NamedTextColor getNamedColor() {
        return this.namedColor;
    }

    /** Leather armor color */
    public Color getArmorColor() {
        return Color.fromRGB(this.textColor.value());
    }

    public Material getWool() {
        return Material.valueOf(this.dyeColor.name() + "_WOOL");
    }

    public Material getGlassPane() {
        return Material.valueOf(this.dyeColor.name() + "_STAINED_GLASS_PANE");
    }
}
