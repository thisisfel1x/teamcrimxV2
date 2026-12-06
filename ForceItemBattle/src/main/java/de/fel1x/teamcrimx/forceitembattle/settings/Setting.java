package de.fel1x.teamcrimx.forceitembattle.settings;

import org.bukkit.Material;

/**
 * Game rules players with {@code forceitembattle.settings} can switch in the waiting lobby. The order is the order
 * in the settings inventory.
 */
public enum Setting {

    BACKPACK("Backpack", "Jedes Team bekommt einen gemeinsamen Backpack (/backpack)", Material.CHEST, true),
    NO_HUNGER("Kein Hunger", "Die Hungerleiste bleibt das ganze Spiel über voll", Material.COOKED_BEEF, true),
    NO_DAMAGE("Kein Schaden", "Spieler verlieren während des Spiels keine Herzen", Material.GOLDEN_APPLE, false),
    STARTER_TOOLS("Starter-Tools", "Unzerstörbare Diamantspitzhacke und -axt mit Effizienz I", Material.DIAMOND_PICKAXE, false);

    private final String displayName;
    private final String description;
    private final Material icon;
    private final boolean enabledByDefault;

    Setting(String displayName, String description, Material icon, boolean enabledByDefault) {
        this.displayName = displayName;
        this.description = description;
        this.icon = icon;
        this.enabledByDefault = enabledByDefault;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public String getDescription() {
        return this.description;
    }

    public Material getIcon() {
        return this.icon;
    }

    public boolean isEnabledByDefault() {
        return this.enabledByDefault;
    }
}
