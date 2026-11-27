package de.fel1x.teamcrimx.bedwars.special;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

/**
 * Shop items with own behaviour. The id is stored in the item, so renamed or dropped items keep working.
 *
 * @see SpecialItemListener
 */
public enum SpecialItem {

    RESCUE_PLATFORM,
    WARP_POWDER,
    PARACHUTE,
    TNT_SHEEP,
    TEAM_CHEST;

    private static NamespacedKey key;

    public static void init(Plugin plugin) {
        key = new NamespacedKey(plugin, "bw_special");
    }

    public void mark(ItemMeta meta) {
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, this.name());
    }

    public static @Nullable SpecialItem of(@Nullable ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        String value = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (value == null) {
            return null;
        }
        try {
            return valueOf(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
