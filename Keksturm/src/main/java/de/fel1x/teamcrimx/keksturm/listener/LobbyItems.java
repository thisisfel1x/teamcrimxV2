package de.fel1x.teamcrimx.keksturm.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Hotbar items of the waiting lobby. Join and quit of a round are handled by the match itself
 * ({@link de.fel1x.teamcrimx.keksturm.KtMatch}).
 */
public final class LobbyItems {

    public static final int SLOT_TEAMS = 0;
    public static final int SLOT_FORCEMAP = 1;
    /** the particle switch is on the third slot */
    public static final int SLOT_PARTICLES = 2;
    public static final int SLOT_MAP_VOTE = 3;
    public static final int SLOT_LEAVE = 8;

    public static final ItemStack TEAMS = new ItemBuilder(Material.WHITE_BED)
            .setName(Messages.itemName("Wähle dein Team", NamedTextColor.GREEN)).toItemStack();
    public static final ItemStack FORCEMAP = new ItemBuilder(Material.REDSTONE_TORCH)
            .setName(Messages.itemName("Forcemap", NamedTextColor.RED)).toItemStack();
    public static final ItemStack PARTICLES = new ItemBuilder(Material.BLAZE_POWDER)
            .setName(Messages.itemName("Partikel ein/aus", NamedTextColor.YELLOW)).toItemStack();
    public static final ItemStack LEAVE = new ItemBuilder(Material.MAGMA_CREAM)
            .setName(Messages.itemName("Zurück zur Lobby", NamedTextColor.RED)).toItemStack();

    private LobbyItems() {
    }
}
