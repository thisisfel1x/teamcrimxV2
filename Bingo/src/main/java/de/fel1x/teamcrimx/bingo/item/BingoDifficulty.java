package de.fel1x.teamcrimx.bingo.item;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;

/**
 * Difficulty of a single item and of a whole round. A round mixes items of all difficulties,
 * the round difficulty only shifts the weights (see {@link #weights()}).
 */
public enum BingoDifficulty {

    EASY("Einfach", NamedTextColor.GREEN, Material.LIME_DYE, new int[]{16, 4, 0}),
    NORMAL("Normal", NamedTextColor.GOLD, Material.ORANGE_DYE, new int[]{7, 9, 4}),
    HARD("Schwer", NamedTextColor.RED, Material.RED_DYE, new int[]{4, 7, 9});

    private final String displayName;
    private final TextColor color;
    private final Material icon;
    private final int[] weights;

    BingoDifficulty(String displayName, TextColor color, Material icon, int[] weights) {
        this.displayName = displayName;
        this.color = color;
        this.icon = icon;
        this.weights = weights;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public TextColor getColor() {
        return this.color;
    }

    public Material getIcon() {
        return this.icon;
    }

    /**
     * @return chance weights for easy, normal and hard items in a round of this difficulty
     */
    public int[] weights() {
        return this.weights;
    }
}
