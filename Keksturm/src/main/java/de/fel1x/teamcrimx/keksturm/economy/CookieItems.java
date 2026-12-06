package de.fel1x.teamcrimx.keksturm.economy;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Cookies and cookie blocks as items. Both carry a marker in their data, so normal cookies or bricks
 * never count. Cookies cannot be eaten.
 */
public final class CookieItems {

    public static final TextColor COOKIE_COLOR = TextColor.color(0xC68642);

    private static NamespacedKey cookieKey;
    private static NamespacedKey blockKey;
    private static Material blockMaterial = Material.BRICKS;
    private static ItemStack cookieTemplate;
    private static ItemStack blockTemplate;

    private CookieItems() {
    }

    public static void init(Plugin plugin, Material cookieBlock) {
        cookieKey = new NamespacedKey(plugin, "kt_cookie");
        blockKey = new NamespacedKey(plugin, "kt_cookie_block");
        blockMaterial = cookieBlock;

        cookieTemplate = new ItemBuilder(Material.COOKIE)
                .setName(Messages.itemName("Cookie", COOKIE_COLOR))
                .editMeta(meta -> meta.getPersistentDataContainer().set(cookieKey, PersistentDataType.BYTE, (byte) 1))
                .toItemStack();
        cookieTemplate.unsetData(DataComponentTypes.CONSUMABLE);
        cookieTemplate.unsetData(DataComponentTypes.FOOD);

        blockTemplate = new ItemBuilder(cookieBlock)
                .setName(Messages.itemName("Cookie-Block", COOKIE_COLOR))
                .setLore(Messages.item("Platziere ihn, dann wachsen regelmäßig Cookies", TextColor.color(0xAAAAAA)))
                .editMeta(meta -> meta.getPersistentDataContainer().set(blockKey, PersistentDataType.BYTE, (byte) 1))
                .toItemStack();
    }

    /** @return the block of towers and cookie blocks */
    public static Material getBlockMaterial() {
        return blockMaterial;
    }

    public static ItemStack cookie(int amount) {
        ItemStack item = cookieTemplate.clone();
        item.setAmount(Math.max(1, Math.min(amount, item.getMaxStackSize())));
        return item;
    }

    public static ItemStack cookieBlock(int amount) {
        ItemStack item = blockTemplate.clone();
        item.setAmount(Math.max(1, Math.min(amount, item.getMaxStackSize())));
        return item;
    }

    public static boolean isCookie(@Nullable ItemStack item) {
        return has(item, cookieKey);
    }

    public static boolean isCookieBlock(@Nullable ItemStack item) {
        return has(item, blockKey);
    }

    private static boolean has(@Nullable ItemStack item, NamespacedKey key) {
        return item != null && !item.isEmpty() && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(key);
    }

    public static int countCookies(Player player) {
        return count(player, CookieItems::isCookie);
    }

    public static int countBlocks(Player player) {
        return count(player, CookieItems::isCookieBlock);
    }

    public static void removeCookies(Player player, int amount) {
        remove(player, amount, CookieItems::isCookie);
    }

    public static void removeBlocks(Player player, int amount) {
        remove(player, amount, CookieItems::isCookieBlock);
    }

    /**
     * Gives cookies in stacks; what does not fit is dropped at the feet of the player.
     */
    public static void giveCookies(Player player, int amount) {
        int left = amount;
        while (left > 0) {
            int stack = Math.min(64, left);
            give(player, cookie(stack));
            left -= stack;
        }
    }

    public static void give(Player player, ItemStack item) {
        player.getInventory().addItem(item).values().forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest));
    }

    private static int count(Player player, Predicate<ItemStack> filter) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (filter.test(item)) {
                count += item.getAmount();
            }
        }
        return count;
    }

    private static void remove(Player player, int amount, Predicate<ItemStack> filter) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        int left = amount;
        for (int slot = 0; slot < contents.length && left > 0; slot++) {
            ItemStack item = contents[slot];
            if (!filter.test(item)) {
                continue;
            }
            int take = Math.min(left, item.getAmount());
            left -= take;
            if (take == item.getAmount()) {
                inventory.setItem(slot, null);
            } else {
                item.setAmount(item.getAmount() - take);
            }
        }
    }
}
