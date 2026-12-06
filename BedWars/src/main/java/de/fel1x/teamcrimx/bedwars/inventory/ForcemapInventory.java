package de.fel1x.teamcrimx.bedwars.inventory;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.arena.ArenaConfig;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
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
 * Lets players with {@code bedwars.forcemap} pick another map of the same mode before the round.
 * Built once per match - the playable maps do not change while the server runs.
 */
public final class ForcemapInventory {

    public static final String PERMISSION = "bedwars.forcemap";

    private final BedWarsMatch match;
    private final PaginatedGui gui;

    public ForcemapInventory(BedWarsMatch match, List<ArenaConfig> maps) {
        this.match = match;
        this.gui = Gui.paginated().title(Component.text("● Forcemap")).rows(4).pageSize(36).disableAllInteractions().create();

        for (ArenaConfig map : maps) {
            ItemStack item = new ItemBuilder(Material.PAPER)
                    .setName(Messages.itemName(map.getName(), NamedTextColor.GRAY))
                    .setLore(Component.empty(),
                            Messages.join(NamedTextColor.GRAY, "Modus", Prefix.SEPARATOR, Messages.text(map.getMode().getName(), NamedTextColor.AQUA)),
                            Messages.join(NamedTextColor.GRAY, "Erbauer", Prefix.SEPARATOR, Messages.text(map.getBuilder(), NamedTextColor.AQUA)),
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
            case SUCCESS -> player.sendMessage(Messages.info(BedWars.PREFIX, "Die Map ", Messages.hl(map.getName()), " wird geladen"));
            case ALREADY_SELECTED -> player.sendMessage(Messages.error(BedWars.PREFIX, "Diese Map ist bereits ausgewählt"));
            case LOADING -> player.sendMessage(Messages.error(BedWars.PREFIX, "Es wird gerade schon eine Map geladen"));
            case TOO_LATE -> player.sendMessage(Messages.error(BedWars.PREFIX, "Du kannst die Map nicht mehr ändern"));
        }
    }
}
