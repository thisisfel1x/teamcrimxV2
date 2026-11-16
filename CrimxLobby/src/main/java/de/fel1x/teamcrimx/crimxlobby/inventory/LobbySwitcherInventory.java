package de.fel1x.teamcrimx.crimxlobby.inventory;

import de.dytanic.cloudnet.driver.service.ServiceInfoSnapshot;
import de.dytanic.cloudnet.ext.bridge.BridgeServiceProperty;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.util.ServiceCache;
import de.fel1x.teamcrimx.crimxpaper.utils.Heads;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import dev.triumphteam.gui.guis.PaginatedGui;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;

/**
 * Lists all lobby servers. One inventory for all players which is rebuilt from the service
 * cache only while it is open and only if something changed.
 */
public final class LobbySwitcherInventory {

    private final CrimxLobby plugin;
    private final String lobbyTask;
    private final String ownServer = CrimxAPI.get().network().getCurrentServerName();
    private final PaginatedGui gui;
    private String shownState = "";

    public LobbySwitcherInventory(CrimxLobby plugin) {
        this.plugin = plugin;
        this.lobbyTask = plugin.getConfig().getString("lobby-task", "Lobby");

        this.gui = Gui.paginated().title(Component.text("● Lobby wechseln")).rows(6)
                .pageSize(Guis.CONTENT_SIZE).disableAllInteractions().create();
        Guis.frame(this.gui);
        Guis.pageArrows(this.gui);

        Bukkit.getScheduler().runTaskTimer(plugin, () -> this.refresh(false), 100L, 40L);
    }

    public void open(Player player) {
        this.refresh(true);
        this.gui.open(player);
    }

    private void refresh(boolean force) {
        if (!force && this.gui.getInventory().getViewers().isEmpty()) {
            return;
        }

        List<ServiceInfoSnapshot> lobbies = this.plugin.getServiceCache().getServicesByTask(this.lobbyTask).stream()
                .filter(ServiceCache::isOnline)
                .sorted(Comparator.comparingInt(service -> service.getServiceId().getTaskServiceId()))
                .toList();

        // name:online/max of every lobby - if this did not change there is nothing to redraw
        StringBuilder state = new StringBuilder();
        int players = 0;
        int slots = 0;
        for (ServiceInfoSnapshot lobby : lobbies) {
            int online = lobby.getProperty(BridgeServiceProperty.ONLINE_COUNT).orElse(0);
            int max = lobby.getProperty(BridgeServiceProperty.MAX_PLAYERS).orElse(0);
            players += online;
            slots += max;
            state.append(lobby.getName()).append(':').append(online).append('/').append(max).append(';');
        }
        if (state.toString().equals(this.shownState)) {
            return;
        }
        this.shownState = state.toString();

        this.gui.updateItem(1, 5, ItemBuilder.skull(Heads.INFORMATION)
                .setName(Messages.itemName("Informationen", NamedTextColor.YELLOW))
                .setLore(Component.empty(),
                        Messages.join(NamedTextColor.GRAY, "Aktuelle Server", Prefix.SEPARATOR,
                                Messages.text(lobbies.size(), NamedTextColor.GREEN)),
                        Messages.join(NamedTextColor.GRAY, "Aktuelle Spieler", Prefix.SEPARATOR,
                                Messages.text(players, NamedTextColor.GREEN), Messages.text("/", NamedTextColor.DARK_GRAY),
                                Messages.text(slots, NamedTextColor.RED)),
                        Component.empty())
                .toItemStack());

        this.gui.clearPageItems();
        for (ServiceInfoSnapshot lobby : lobbies) {
            String name = lobby.getName();
            boolean sameServer = name.equalsIgnoreCase(this.ownServer);

            ItemBuilder item = new ItemBuilder(Material.LIME_DYE)
                    .setName(Messages.itemName(name, NamedTextColor.GREEN))
                    .addGlow(sameServer)
                    .setLore(Component.empty(),
                            Messages.join(NamedTextColor.GRAY, "Aktuelle Spieler", Prefix.SEPARATOR,
                                    Messages.text(lobby.getProperty(BridgeServiceProperty.ONLINE_COUNT).orElse(0), NamedTextColor.GREEN),
                                    Messages.text("/", NamedTextColor.DARK_GRAY),
                                    Messages.text(lobby.getProperty(BridgeServiceProperty.MAX_PLAYERS).orElse(0), NamedTextColor.RED)),
                            Component.empty());
            if (sameServer) {
                item.addLoreLine(Messages.item("Du befindest dich hier", NamedTextColor.GREEN));
            }

            this.gui.addItem(new GuiItem(item.toItemStack(), event -> {
                if (event.getWhoClicked() instanceof Player player && !sameServer) {
                    player.closeInventory();
                    CrimxAPI.get().network().connect(player.getUniqueId(), name);
                }
            }));
        }
        this.gui.update();
    }
}
