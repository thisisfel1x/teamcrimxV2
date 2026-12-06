package de.fel1x.teamcrimx.keksturm.inventory;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.arena.ArenaConfig;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import dev.triumphteam.gui.guis.PaginatedGui;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Lets players with {@code keksturm.forcemap} pick another map of the same variant before the round.
 * Built once - the playable maps of a server do not change while it runs.
 */
public final class ForcemapInventory {

    public static final String PERMISSION = "keksturm.forcemap";

    private final KtMatch match;
    private final PaginatedGui gui;

    public ForcemapInventory(KtMatch match, List<ArenaConfig> maps) {
        this.match = match;
        this.gui = Gui.paginated().title(Component.text("● Forcemap")).rows(4).pageSize(36).disableAllInteractions().create();

        for (ArenaConfig map : maps) {
            ItemStack item = new ItemBuilder(Material.PAPER)
                    .setName(Messages.itemName(map.getName(), NamedTextColor.GRAY))
                    .setLore(Component.empty(),
                            Messages.join(NamedTextColor.GRAY, "Variante", Prefix.SEPARATOR, Messages.text(map.getVariant().getName(), NamedTextColor.AQUA)),
                            Messages.join(NamedTextColor.GRAY, "Erbauer", Prefix.SEPARATOR, Messages.text(map.getBuilder(), NamedTextColor.AQUA)),
                            Messages.join(NamedTextColor.GRAY, "Turmgröße", Prefix.SEPARATOR, Messages.text(map.getTowerSize() + " Blöcke", NamedTextColor.AQUA)),
                            Component.empty())
                    .toItemStack();
            this.gui.addItem(new GuiItem(item, event -> {
                if (event.getWhoClicked() instanceof Player player) {
                    player.closeInventory();
                    this.force(player, map);
                }
            }));
        }
    }

    public void open(Player player) {
        this.gui.open(player);
    }

    private void force(Player player, ArenaConfig map) {
        if (!player.hasPermission(PERMISSION)) {
            return;
        }
        switch (this.match.forceMap(map)) {
            case SUCCESS -> player.sendMessage(Messages.info(Keksturm.PREFIX, "Die Map ", Messages.hl(map.getName()), " wird geladen"));
            case ALREADY_SELECTED -> player.sendMessage(Messages.error(Keksturm.PREFIX, "Diese Map ist bereits ausgewählt"));
            case LOADING -> player.sendMessage(Messages.error(Keksturm.PREFIX, "Es wird gerade schon eine Map geladen"));
            case TOO_LATE -> player.sendMessage(Messages.error(Keksturm.PREFIX, "Du kannst die Map nicht mehr ändern"));
        }
    }
}
