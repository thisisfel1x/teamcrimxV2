package de.fel1x.teamcrimx.mlgwars.inventories;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.objects.GameMap;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import dev.triumphteam.gui.guis.PaginatedGui;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Lets team members with permission pick another map. One inventory for everybody, built once -
 * the maps of a running server never change.
 */
public class ForcemapInventory {

    private final MlgWars mlgWars;
    private final PaginatedGui gui;

    public ForcemapInventory(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
        this.gui = Gui.paginated().title(Component.text("● Forcemap")).rows(4).pageSize(36)
                .disableAllInteractions().create();

        // only maps of the mode this server was started for can ever be forced
        for (GameMap map : mlgWars.getMapManager().getMaps()) {
            if (map.size().getTeamSize() != mlgWars.getTeamSize()) {
                continue;
            }
            ItemStack item = new ItemBuilder(Material.PAPER)
                    .setName(Messages.itemName(map.name(), NamedTextColor.GRAY))
                    .setLore(Component.empty(),
                            Messages.join(NamedTextColor.GRAY, "Größe", Prefix.SEPARATOR, Messages.text(map.size().getName(), NamedTextColor.AQUA)),
                            Messages.join(NamedTextColor.GRAY, "Erbauer", Prefix.SEPARATOR, Messages.text(map.builder(), NamedTextColor.AQUA)),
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

    private void force(Player player, GameMap map) {
        if (!player.hasPermission("mlgwars.forcemap")) {
            return;
        }

        switch (this.mlgWars.getMapManager().force(map)) {
            case SUCCESS -> player.sendMessage(Messages.info(Prefix.MLGWARS, "Die Map ", Messages.hl(map.name()), " wird geladen"));
            case LOADING -> player.sendMessage(Messages.error(Prefix.MLGWARS, "Es wird gerade schon eine Map geladen"));
            case ALREADY_SELECTED -> player.sendMessage(Messages.error(Prefix.MLGWARS, "Diese Map ist bereits ausgewählt"));
            case WRONG_TEAM_SIZE -> player.sendMessage(Messages.error(Prefix.MLGWARS,
                    "Diese Map hat eine andere Teamgröße"));
            case TOO_SMALL -> player.sendMessage(Messages.error(Prefix.MLGWARS,
                    "Diese Map hat zu wenige Plätze (" + map.size().getName() + ") - es wird niemand für eine Map gekickt"));
            case TOO_LATE -> player.sendMessage(Messages.error(Prefix.MLGWARS, "Du kannst die Map nicht mehr ändern"));
            case BROKEN -> player.sendMessage(Messages.error(Prefix.MLGWARS,
                    "Die Map ist nicht vollständig eingerichtet und konnte nicht geladen werden"));
        }
    }
}
