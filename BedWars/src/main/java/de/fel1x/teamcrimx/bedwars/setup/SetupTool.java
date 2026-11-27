package de.fel1x.teamcrimx.bedwars.setup;

import de.fel1x.teamcrimx.bedwars.arena.ResourceType;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

/**
 * The setup hotbar. Every tool works by breaking the target block (the break is cancelled).
 */
public enum SetupTool {

    BOUNDS(0, Material.BLAZE_ROD, "Spielbereich", "Linksklick: Ecke 1, Rechtsklick: Ecke 2", null),
    SPAWN(1, Material.ARMOR_STAND, "Team-Spawn", "Baue den Block ab, auf dem das Team spawnt (Blickrichtung zählt)", null),
    BED(2, Material.RED_BED, "Team-Bett", "Baue eine Hälfte des Betts ab", null),
    SHOP(3, Material.EMERALD, "Shop", "Baue den Block ab, auf dem der Händler steht (Blickrichtung zählt)", null),
    BRONZE(4, Material.BRICK, "Bronze-Spawner", "Baue den Spawner-Block ab", ResourceType.BRONZE),
    IRON(5, Material.IRON_INGOT, "Eisen-Spawner", "Baue den Spawner-Block ab", ResourceType.IRON),
    GOLD(6, Material.GOLD_INGOT, "Gold-Spawner", "Baue den Spawner-Block ab", ResourceType.GOLD),
    TEAM(8, Material.WHITE_WOOL, "Team wechseln", "Rechtsklick wechselt das Team, das du einrichtest", null);

    private static NamespacedKey key;

    private final int slot;
    private final Material material;
    private final String name;
    private final String description;
    private final @Nullable ResourceType resource;

    SetupTool(int slot, Material material, String name, String description, @Nullable ResourceType resource) {
        this.slot = slot;
        this.material = material;
        this.name = name;
        this.description = description;
        this.resource = resource;
    }

    public static void init(Plugin plugin) {
        key = new NamespacedKey(plugin, "bw_setup_tool");
    }

    public static @Nullable SetupTool of(@Nullable ItemStack item) {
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

    public int getSlot() {
        return this.slot;
    }

    public String getName() {
        return this.name;
    }

    public @Nullable ResourceType getResource() {
        return this.resource;
    }

    public ItemStack createItem() {
        return new ItemBuilder(this.material)
                .setName(Messages.itemName(this.name, NamedTextColor.YELLOW))
                .setLore(Messages.item(this.description, NamedTextColor.GRAY))
                .editMeta(meta -> meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, this.name()))
                .toItemStack();
    }
}
