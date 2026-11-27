package de.fel1x.teamcrimx.bedwars.arena;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;

/**
 * The three currencies of classic BedWars.
 *
 * @see de.fel1x.teamcrimx.bedwars.spawner.SpawnerTask
 */
public enum ResourceType {

    BRONZE("Bronze", NamedTextColor.RED, Material.BRICK, 10, 64),
    IRON("Eisen", NamedTextColor.GRAY, Material.IRON_INGOT, 200, 32),
    GOLD("Gold", NamedTextColor.GOLD, Material.GOLD_INGOT, 600, 16);

    private final String displayName;
    private final TextColor color;
    private final Material material;
    private final int intervalTicks;
    private final int cap;

    ResourceType(String displayName, TextColor color, Material material, int intervalTicks, int cap) {
        this.displayName = displayName;
        this.color = color;
        this.material = material;
        this.intervalTicks = intervalTicks;
        this.cap = cap;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public TextColor getColor() {
        return this.color;
    }

    public Material getMaterial() {
        return this.material;
    }

    /** Ticks between two drops of one spawner */
    public int getIntervalTicks() {
        return this.intervalTicks;
    }

    /** Spawners stop dropping when this many items are lying on them */
    public int getCap() {
        return this.cap;
    }
}
