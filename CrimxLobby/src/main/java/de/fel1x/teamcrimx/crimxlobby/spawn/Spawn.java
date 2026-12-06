package de.fel1x.teamcrimx.crimxlobby.spawn;

import org.bukkit.Material;

/**
 * All positions of the lobby, set in the setup menu ({@code /setup}) or with {@code /setup <name>}.
 *
 * @param displayName shown in the setup menu and on the markers
 * @param optional    not needed for a working lobby (games that are not migrated yet)
 */
public enum Spawn {

    SPAWN("Spawn", Material.COMPASS, Category.GENERAL, false),

    SHOP_NPC("Coinshop-NPC", Material.GOLD_INGOT, Category.NPC, false),
    PROFILE_NPC("Selbsthilfezentrale", Material.EMERALD, Category.NPC, false),
    MLGWARS_NPC("MlgWars-NPC", Material.TNT, Category.NPC, false),
    BINGO_NPC("Bingo-NPC", Material.BAMBOO, Category.NPC, false),
    BEDWARS_NPC("BedWars-NPC", Material.RED_BED, Category.NPC, false),
    FORCE_ITEM_BATTLE_NPC("ForceItemBattle-NPC", Material.ITEM_FRAME, Category.NPC, false),
    KEKSTURM_NPC("Keksturm-NPC", Material.COOKIE, Category.NPC, false),

    MLGWARS("MlgWars", Material.TNT_MINECART, Category.NAVIGATOR, false),
    BINGO("Bingo", Material.MAP, Category.NAVIGATOR, false),
    BEDWARS("BedWars", Material.SANDSTONE, Category.NAVIGATOR, false),
    FORCE_ITEM_BATTLE("ForceItemBattle", Material.GLOW_ITEM_FRAME, Category.NAVIGATOR, false),
    KEKSTURM("Keksturm", Material.BRICKS, Category.NAVIGATOR, false),
    FLOOR_IS_LAVA("TheFloorIsLava", Material.LAVA_BUCKET, Category.NAVIGATOR, true),
    CAPTURE_THE_FLAG("CaptureTheFlag", Material.BLUE_BANNER, Category.NAVIGATOR, true);

    /** Groups of the setup menu, one row each */
    public enum Category {
        GENERAL("Allgemein"),
        NPC("NPCs"),
        NAVIGATOR("Navigator-Ziele");

        private final String displayName;

        Category(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return this.displayName;
        }
    }

    private final String displayName;
    private final Material icon;
    private final Category category;
    private final boolean optional;

    Spawn(String displayName, Material icon, Category category, boolean optional) {
        this.displayName = displayName;
        this.icon = icon;
        this.category = category;
        this.optional = optional;
    }

    public String displayName() {
        return this.displayName;
    }

    public Material icon() {
        return this.icon;
    }

    public Category category() {
        return this.category;
    }

    public boolean isOptional() {
        return this.optional;
    }
}
