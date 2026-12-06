package de.fel1x.teamcrimx.keksturm.item;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Items with their own behavior ({@link SpecialItemListener}), recognized by a marker in their data.
 */
public enum SpecialItem {

    TOWER(Material.MAGMA_CREAM, "Tower", NamedTextColor.RED, "Rechtsklick baut dich sofort nach oben"),
    TELEPORTER(Material.GUNPOWDER, "Teleporter", NamedTextColor.LIGHT_PURPLE, "Bringt dich nach 3 Sekunden zurück in deine Basis"),
    COOKIE_BREAKER(Material.REDSTONE_TORCH, "Cookiebreaker", NamedTextColor.RED, "Rechtsklick zerstört gegnerische Cookie-Blöcke"),
    MINE(Material.STONE_PRESSURE_PLATE, "Mine", NamedTextColor.DARK_RED, "Explodiert, wenn ein Gegner darüber läuft"),
    TRAP(Material.STRING, "Falle", NamedTextColor.GRAY, "Verlangsamt und blendet Gegner"),
    CLOUD_BLOCK(Material.WHITE_WOOL, "Wolkenblock", NamedTextColor.WHITE, "Verschwindet nach einigen Sekunden"),
    TOWER_TELEPORT(Material.AMETHYST_SHARD, "Tower-Teleport", NamedTextColor.LIGHT_PURPLE, "Rechtsklick teleportiert dich auf euren Turm"),
    PROGRESS(Material.NETHER_STAR, "Fortschritte", NamedTextColor.YELLOW, "Rechtsklick zeigt deine Fortschritte");

    private static NamespacedKey key;
    private static NamespacedKey usesKey;

    private final Material material;
    private final String displayName;
    private final TextColor color;
    private final String description;

    SpecialItem(Material material, String displayName, TextColor color, String description) {
        this.material = material;
        this.displayName = displayName;
        this.color = color;
        this.description = description;
    }

    public static void init(Plugin plugin) {
        key = new NamespacedKey(plugin, "kt_special");
        usesKey = new NamespacedKey(plugin, "kt_uses");
    }

    public static @Nullable SpecialItem of(@Nullable ItemStack item) {
        if (item == null || item.isEmpty() || !item.hasItemMeta()) {
            return null;
        }
        String value = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (value == null) {
            return null;
        }
        try {
            return valueOf(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public Material getMaterial() {
        return this.material;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public String getDescription() {
        return this.description;
    }

    public ItemStack create() {
        return this.create(1);
    }

    public ItemStack create(int amount) {
        return new ItemBuilder(this.material, amount)
                .setName(Messages.itemName(this.displayName, this.color))
                .setLore(Messages.item(this.description, NamedTextColor.GRAY))
                .editMeta(meta -> meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, this.name()))
                .toItemStack();
    }

    /**
     * A cookie breaker with the given number of uses.
     */
    public static ItemStack cookieBreaker(int uses) {
        ItemStack item = COOKIE_BREAKER.create();
        setUses(item, uses);
        return item;
    }

    public static int getUses(ItemStack item) {
        return item.getItemMeta().getPersistentDataContainer().getOrDefault(usesKey, PersistentDataType.INTEGER, 0);
    }

    public static void setUses(ItemStack item, int uses) {
        item.editMeta(meta -> {
            PersistentDataContainer container = meta.getPersistentDataContainer();
            container.set(usesKey, PersistentDataType.INTEGER, uses);
            meta.lore(List.of(Messages.item(COOKIE_BREAKER.description, NamedTextColor.GRAY),
                    Messages.join(NamedTextColor.GRAY, "Benutzungen", Prefix.SEPARATOR, Messages.hl(uses))
                            .decoration(TextDecoration.ITALIC, false)));
        });
    }
}
