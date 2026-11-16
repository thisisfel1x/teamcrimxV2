package de.fel1x.teamcrimx.crimxlobby.inventory;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.Heads;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.BaseGui;
import dev.triumphteam.gui.guis.GuiItem;
import dev.triumphteam.gui.guis.PaginatedGui;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Building blocks shared by all lobby inventories. The item stacks are created once and reused.
 */
final class Guis {

    /** Number of content slots between header and footer of a framed 6 row inventory */
    static final int CONTENT_SIZE = 27;

    private static final ItemStack FILLER = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE)
            .setName(Component.empty()).toItemStack();
    private static final ItemStack PREVIOUS = ItemBuilder.skull(Heads.ARROW_LEFT)
            .setName(Messages.itemName("Vorherige Seite", NamedTextColor.GRAY)).toItemStack();
    private static final ItemStack NEXT = ItemBuilder.skull(Heads.ARROW_RIGHT)
            .setName(Messages.itemName("Nächste Seite", NamedTextColor.GRAY)).toItemStack();

    private Guis() {
    }

    static GuiItem filler() {
        return new GuiItem(FILLER);
    }

    /**
     * Fills the two header rows and the footer row with glass, the three rows in between stay free.
     */
    static void frame(BaseGui gui) {
        for (int column = 1; column <= 9; column++) {
            gui.setItem(1, column, filler());
            gui.setItem(2, column, filler());
            gui.setItem(gui.getRows(), column, filler());
        }
    }

    /**
     * Adds the page arrows to the last two slots of the footer.
     */
    static void pageArrows(PaginatedGui gui) {
        gui.setItem(gui.getRows(), 8, new GuiItem(PREVIOUS, event -> gui.previous()));
        gui.setItem(gui.getRows(), 9, new GuiItem(NEXT, event -> gui.next()));
    }

    /** {@code Name ● aktiviert / deaktiviert} */
    static Component toggleName(String name, boolean enabled) {
        return Component.text().append(Component.text(name, NamedTextColor.YELLOW)).append(Prefix.SEPARATOR)
                .append(Component.text(enabled ? "aktiviert" : "deaktiviert",
                        enabled ? NamedTextColor.GREEN : NamedTextColor.RED)).build();
    }
}
