package de.fel1x.teamcrimx.keksturm.machine;

import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

/**
 * The machines of the trader. Their look comes from structures saved on the setup server
 * ({@code /kt setup machine <typ>}); without structure a machine is a single block.
 */
public enum MachineType {

    PLANT("Pflanze", Material.SWEET_BERRIES, Material.MOSS_BLOCK, "Der günstigste Einstieg"),
    WELL("Brunnen", Material.CAULDRON, Material.CAULDRON, "Schöpft regelmäßig Cookies"),
    FACTORY("Fabrik", Material.FURNACE, Material.BLAST_FURNACE, "Produziert wie am Fließband"),
    FENCE_GENERATOR("Zaungenerator", Material.OAK_FENCE, Material.OAK_PLANKS, "Produziert Zäune zum Schutz des Turms"),
    COOKIE_TREE("Cookiebaum", Material.OAK_LEAVES, Material.OAK_LEAVES, "Ein großer Baum voller Cookies"),
    DRILL("Bohrer", Material.HOPPER, Material.PISTON, "Bohrt Cookies aus dem Boden"),
    SHRINE("Schrein", Material.ENCHANTING_TABLE, Material.ENCHANTING_TABLE, "Die stärkste Maschine");

    private final String displayName;
    private final Material icon;
    private final Material fallbackBlock;
    private final String description;

    MachineType(String displayName, Material icon, Material fallbackBlock, String description) {
        this.displayName = displayName;
        this.icon = icon;
        this.fallbackBlock = fallbackBlock;
        this.description = description;
    }

    public static @Nullable MachineType byName(@Nullable String name) {
        for (MachineType type : values()) {
            if (type.name().equalsIgnoreCase(name) || type.displayName.equalsIgnoreCase(name)) {
                return type;
            }
        }
        return null;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public Material getIcon() {
        return this.icon;
    }

    /** @return the block a machine consists of while no structure was saved for it */
    public Material getFallbackBlock() {
        return this.fallbackBlock;
    }

    public String getDescription() {
        return this.description;
    }
}
