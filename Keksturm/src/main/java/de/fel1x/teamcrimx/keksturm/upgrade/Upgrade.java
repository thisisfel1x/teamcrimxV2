package de.fel1x.teamcrimx.keksturm.upgrade;

import org.bukkit.Material;

/**
 * The team upgrades of the witch. The number of levels is the number of prices in the configuration.
 */
public enum Upgrade {

    EFFICIENCY(Category.GENERAL, "Effizienz", Material.IRON_PICKAXE, "Effizienz auf den Spitzhacken deines Teams"),
    SPEED(Category.GENERAL, "Schnelligkeit", Material.SUGAR, "Dauerhafte Geschwindigkeit für dein Team"),
    ARMOR(Category.GENERAL, "Rüstung", Material.LEATHER_CHESTPLATE, "Komplette Lederrüstung für dein Team"),
    DROP_BONUS(Category.GENERAL, "Dropbonus", Material.GOLD_BLOCK, "Chance auf doppelte Cookies an Goldblöcken"),
    QUICK_SPAWN(Category.GENERAL, "Quick Spawn", Material.CLOCK, "Cookie-Blöcke und Maschinen produzieren schneller"),
    DISCOUNT(Category.GENERAL, "Rabatt", Material.EMERALD, "Stufe I: Händler günstiger, Stufe II: Hexe günstiger"),
    SPY(Category.GENERAL, "Spion", Material.SPYGLASS, "Zeigt den Fortschritt der gegnerischen Türme"),
    EASY_DEPOSIT(Category.GENERAL, "Einfaches Einzahlen", Material.HOPPER, "Linksklick auf den Bankier zahlt alle Cookies ein"),

    THRIFT(Category.TOWER, "Sparsamkeit", Material.BRICK, "Chance, dass ein Turmblock nichts kostet"),
    BUILD_SPEED(Category.TOWER, "Geschwindigkeit", Material.FEATHER, "Der Turm wird schneller gebaut"),
    RESISTANCE(Category.TOWER, "Resistenz", Material.OBSIDIAN, "Abbaulähmung für Gegner am Turm, TNT richtet weniger Schaden an"),
    GUARD(Category.TOWER, "Wächter", Material.BELL, "Stufe I: Warnung bei Gegnern am Turm, Stufe II: Gegner leuchten"),
    TOWER_TELEPORT(Category.TOWER, "Tower-Teleport", Material.AMETHYST_SHARD, "Teleportiert dich auf euren Turm"),

    HEALING(Category.BASE, "Heilung", Material.GLISTERING_MELON_SLICE, "Verbündete in der Basis regenerieren Leben"),
    STRENGTH(Category.BASE, "Modifizierte Stärke", Material.BLAZE_POWDER, "Verbündete in der Basis machen mehr Schaden"),
    SLOWNESS(Category.BASE, "Langsamkeit", Material.COBWEB, "Gegner in eurer Basis sind langsamer"),
    WEAKNESS(Category.BASE, "Schwäche", Material.FERMENTED_SPIDER_EYE, "Gegner in eurer Basis sind schwächer"),
    SECURITY(Category.BASE, "Sicherheit", Material.ENDER_EYE, "Gegner bei euren Maschinen sind blind");

    public enum Category {
        GENERAL("Allgemein", Material.NETHER_STAR),
        TOWER("Turm", Material.BRICKS),
        BASE("Basis", Material.RED_BED);

        private final String displayName;
        private final Material icon;

        Category(String displayName, Material icon) {
            this.displayName = displayName;
            this.icon = icon;
        }

        public String getDisplayName() {
            return this.displayName;
        }

        public Material getIcon() {
            return this.icon;
        }
    }

    private final Category category;
    private final String displayName;
    private final Material icon;
    private final String description;

    Upgrade(Category category, String displayName, Material icon, String description) {
        this.category = category;
        this.displayName = displayName;
        this.icon = icon;
        this.description = description;
    }

    public Category getCategory() {
        return this.category;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    /** {@code Effizienz II} */
    public String getDisplayName(int level) {
        return this.displayName + (level > 0 ? " " + roman(level) : "");
    }

    public Material getIcon() {
        return this.icon;
    }

    public String getDescription() {
        return this.description;
    }

    public static String roman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(level);
        };
    }
}
