package de.fel1x.teamcrimx.keksturm.setup;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.keksturm.config.Names;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

/**
 * The setup hotbar. Position tools capture the block that is broken (the break is cancelled).
 */
public enum SetupTool {

    SELECTION(0, Material.BLAZE_ROD, "Auswahl", "Linksklick: Ecke 1, Rechtsklick: Ecke 2, Sneak-Rechtsklick: Auswahl verwenden"),
    SPAWN(1, Material.ARMOR_STAND, "Team-Spawn", "Baue den Block ab, auf dem das Team spawnt (Blickrichtung zählt)"),
    NPC(2, Material.EMERALD, "NPC", "Baue den Block ab, auf dem ein NPC stehen soll (Blickrichtung zählt)"),
    APPRENTICE(3, Material.BRICK, null, "Baue den Block ab, auf dem der Lehrling beim Bauen steht"),
    TOWER(4, Material.MAGENTA_GLAZED_TERRACOTTA, "Turm", "Baue einen Markierungsblock des Turms ab, alle verbundenen werden übernommen"),
    SPECTATOR(5, Material.COMPASS, "Spectator-Spawn", "Baue den Block ab, über dem Zuschauer starten (Blickrichtung zählt)"),
    DISPLAY(6, Material.SPYGLASS, "Anzeige", "Rechtsklick zeigt alle gesetzten Positionen und Bereiche"),
    TEAM(8, Material.WHITE_WOOL, "Team wechseln", "Rechtsklick wechselt das Team, das du einrichtest");

    private static NamespacedKey key;
    private static Material towerMarker = Material.MAGENTA_GLAZED_TERRACOTTA;

    private final int slot;
    private final Material material;
    private final @Nullable String name;
    private final String description;

    SetupTool(int slot, Material material, @Nullable String name, String description) {
        this.slot = slot;
        this.material = material;
        this.name = name;
        this.description = description;
    }

    public static void init(Plugin plugin, Material marker) {
        key = new NamespacedKey(plugin, "kt_setup_tool");
        towerMarker = marker;
    }

    public static @Nullable SetupTool of(@Nullable ItemStack item) {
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

    public int getSlot() {
        return this.slot;
    }

    public String getName() {
        // the apprentice is named in the configuration
        return this.name != null ? this.name : "Startpunkt " + Names.apprentice();
    }

    public ItemStack createItem() {
        return new ItemBuilder(this == TOWER ? towerMarker : this.material)
                .setName(Messages.itemName(this.getName(), NamedTextColor.YELLOW))
                .setLore(Messages.item(this.description, NamedTextColor.GRAY))
                .editMeta(meta -> meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, this.name()))
                .toItemStack();
    }
}
