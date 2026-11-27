package de.fel1x.teamcrimx.bingo.settings;

import org.bukkit.Material;

/**
 * Options of a round which players with permission can change in the waiting lobby.
 */
public enum Setting {

    EVENTS("Events", Material.ENDER_EYE, "Zufällige Events während der Runde", true),
    DAYLIGHT_CYCLE("Tageszyklus", Material.LANTERN, "Tag und Nacht wechseln sich ab", true),
    MOB_SPAWNING("Mobspawning", Material.ZOMBIE_HEAD, "Monster und Tiere spawnen", true),
    HUNGER("Hunger", Material.BREAD, "Spieler bekommen Hunger", true),
    FALL_DAMAGE("Fallschaden", Material.DIAMOND_BOOTS, "Spieler nehmen Fallschaden", true),
    PVP("Spielerschaden", Material.IRON_SWORD, "Spieler können sich gegenseitig verletzen", false),
    RANDOMIZER("Randomizer", Material.DIAMOND_PICKAXE, "Blöcke droppen zufällige Items", false),
    CRAFT_RANDOMIZER("Crafting Randomizer", Material.CRAFTING_TABLE, "Rezepte ergeben zufällige Items", false);

    private final String displayName;
    private final Material icon;
    private final String description;
    private final boolean defaultValue;

    Setting(String displayName, Material icon, String description, boolean defaultValue) {
        this.displayName = displayName;
        this.icon = icon;
        this.description = description;
        this.defaultValue = defaultValue;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public Material getIcon() {
        return this.icon;
    }

    public String getDescription() {
        return this.description;
    }

    public boolean getDefaultValue() {
        return this.defaultValue;
    }
}
