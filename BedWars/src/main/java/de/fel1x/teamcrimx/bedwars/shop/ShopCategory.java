package de.fel1x.teamcrimx.bedwars.shop;

import org.bukkit.Material;

/**
 * Categories of the shop, shown in the first row.
 */
public enum ShopCategory {

    BLOCKS("Blöcke", Material.SANDSTONE),
    ARMOR("Rüstung", Material.CHAINMAIL_CHESTPLATE),
    PICKAXES("Spitzhacken", Material.STONE_PICKAXE),
    SWORDS("Schwerter", Material.GOLDEN_SWORD),
    BOWS("Bögen", Material.BOW),
    FOOD("Nahrung", Material.COOKED_BEEF),
    POTIONS("Tränke", Material.POTION),
    SPECIAL("Spezial", Material.TNT);

    private final String displayName;
    private final Material icon;

    ShopCategory(String displayName, Material icon) {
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
