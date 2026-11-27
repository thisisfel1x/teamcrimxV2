package de.fel1x.teamcrimx.bedwars.shop;

import de.fel1x.teamcrimx.bedwars.arena.ResourceType;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * The currency items. Spawned items carry a marker, so only spawner drops count as money.
 */
public final class Currency {

    private static NamespacedKey key;
    private static final Map<ResourceType, ItemStack> ITEMS = new EnumMap<>(ResourceType.class);

    private Currency() {
    }

    public static void init(Plugin plugin) {
        key = new NamespacedKey(plugin, "bw_currency");
        for (ResourceType type : ResourceType.values()) {
            ITEMS.put(type, new ItemBuilder(type.getMaterial())
                    .setName(Messages.item(type.getDisplayName(), type.getColor()))
                    .editMeta(meta -> meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, type.name()))
                    .toItemStack());
        }
    }

    /** @return a new stack of one currency item */
    public static ItemStack create(ResourceType type) {
        return ITEMS.get(type).clone();
    }

    public static @Nullable ResourceType typeOf(@Nullable ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        String value = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (value == null) {
            return null;
        }
        try {
            return ResourceType.valueOf(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static int count(Player player, ResourceType type) {
        int amount = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (typeOf(item) == type) {
                amount += item.getAmount();
            }
        }
        return amount;
    }

    /**
     * Removes the amount from the inventory. Check {@link #count} first.
     */
    public static void remove(Player player, ResourceType type, int amount) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getStorageContents();
        for (int slot = 0; slot < contents.length && amount > 0; slot++) {
            ItemStack item = contents[slot];
            if (typeOf(item) != type) {
                continue;
            }
            int taken = Math.min(amount, item.getAmount());
            amount -= taken;
            if (taken == item.getAmount()) {
                contents[slot] = null;
            } else {
                item.setAmount(item.getAmount() - taken);
            }
        }
        inventory.setStorageContents(contents);
    }
}
