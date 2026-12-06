package de.fel1x.teamcrimx.keksturm.arena;

import de.fel1x.teamcrimx.keksturm.config.Names;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;

/**
 * The four NPCs of every base.
 */
public enum NpcType {

    /** items and machines */
    TRADER(NamedTextColor.GOLD, Material.EMERALD),
    /** team upgrades */
    WITCH(NamedTextColor.DARK_PURPLE, Material.BREWING_STAND),
    /** team account */
    BANKER(NamedTextColor.GREEN, Material.GOLD_INGOT),
    /** takes cookies for the tower, the apprentice builds it */
    BUILDER(NamedTextColor.AQUA, Material.BRICKS);

    private final TextColor color;
    private final Material icon;

    NpcType(TextColor color, Material icon) {
        this.color = color;
        this.icon = icon;
    }

    public String getDisplayName() {
        return switch (this) {
            case TRADER -> "Händler";
            case WITCH -> "Hexe";
            case BANKER -> "Bankier";
            case BUILDER -> Names.builder();
        };
    }

    public TextColor getColor() {
        return this.color;
    }

    public Material getIcon() {
        return this.icon;
    }
}
