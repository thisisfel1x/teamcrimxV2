package de.fel1x.teamcrimx.crimxlobby.npc;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The servers of one variant: open rounds to join, running rounds to watch and servers that are
 * starting, each with players, map and description. Shared by all players, only changed slots are
 * replaced.
 */
final class ServerMenu {

    private static final int FIRST_SERVER_SLOT = 18;
    private static final int SERVER_SLOTS = 36;
    private static final int EMPTY_HINT_SLOT = 31;

    private enum State {
        OPEN, RUNNING, STARTING
    }

    /** what a slot shows; the item is only rebuilt when this changes */
    private record View(String name, State state, int players, int maxPlayers, @Nullable String map, String motd) {
    }

    private final CrimxLobby plugin;
    private final QuickJoinVariant variant;
    private final Gui gui;
    private final Map<Integer, View> shown = new HashMap<>();
    private boolean hintShown;

    ServerMenu(CrimxLobby plugin, QuickJoinVariant variant, Consumer<Player> back) {
        this.plugin = plugin;
        this.variant = variant;
        this.gui = Gui.gui().title(Component.text("● " + variant.displayName())).rows(6).disableAllInteractions().create();
        GuiItem filler = new GuiItem(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName(Component.empty()).toItemStack());
        for (int slot = 0; slot < FIRST_SERVER_SLOT; slot++) {
            this.gui.setItem(slot, filler);
        }
        this.gui.setItem(0, new GuiItem(new ItemBuilder(Material.ARROW)
                .setName(Messages.itemName("Zurück", NamedTextColor.GRAY)).toItemStack(), event -> {
            if (event.getWhoClicked() instanceof Player player) {
                back.accept(player);
            }
        }));
        this.gui.setItem(4, new GuiItem(new ItemBuilder(Material.NETHER_STAR)
                .setName(Messages.itemName("Schnellsuche", NamedTextColor.LIGHT_PURPLE))
                .setLore(Messages.item("Du kommst in die nächste offene Runde", NamedTextColor.GRAY),
                        Messages.item("oder es startet eine neue", NamedTextColor.GRAY))
                .toItemStack(), event -> {
            if (event.getWhoClicked() instanceof Player player) {
                player.closeInventory();
                this.plugin.getQuickJoin().request(player, this.variant);
            }
        }));
    }

    void open(Player player) {
        this.refresh();
        this.gui.open(player);
    }

    void tick() {
        if (!this.gui.getInventory().getViewers().isEmpty()) {
            this.refresh();
        }
    }

    private void refresh() {
        List<ServerInfo> servers = new ArrayList<>(this.plugin.getServiceCache().getServers().stream()
                .filter(this.variant.matches()).filter(QuickJoinService::isGameServer)
                .filter(server -> server.online() || server.starting())
                .toList());
        // open rounds first (the fullest on top), then running ones, then starting ones
        servers.sort(Comparator.comparing(ServerMenu::state).thenComparing(Comparator.comparingInt(ServerInfo::onlineCount).reversed())
                .thenComparing(ServerInfo::name));

        boolean hint = servers.isEmpty();
        for (int index = 0; index < SERVER_SLOTS; index++) {
            int slot = FIRST_SERVER_SLOT + index;
            if (hint && slot == EMPTY_HINT_SLOT) {
                continue;
            }
            ServerInfo server = index < servers.size() ? servers.get(index) : null;
            View view = server != null ? new View(server.name(), state(server), server.onlineCount(), server.maxPlayers(),
                    server.stringProperty("map"), server.motd()) : null;
            if (Objects.equals(this.shown.get(slot), view)) {
                continue;
            }
            if (view == null) {
                this.shown.remove(slot);
                this.gui.removeItem(slot);
            } else {
                this.shown.put(slot, view);
                this.gui.updateItem(slot, this.item(view));
            }
        }

        if (hint != this.hintShown) {
            this.hintShown = hint;
            this.shown.remove(EMPTY_HINT_SLOT);
            if (hint) {
                this.gui.updateItem(EMPTY_HINT_SLOT, new GuiItem(new ItemBuilder(Material.PAPER)
                        .setName(Messages.itemName("Gerade läuft kein Server", NamedTextColor.GRAY))
                        .setLore(Messages.item("Die Schnellsuche startet einen", NamedTextColor.GRAY)).toItemStack()));
            } else {
                this.gui.removeItem(EMPTY_HINT_SLOT);
            }
        }
    }

    private static State state(ServerInfo server) {
        if (!server.online()) {
            return State.STARTING;
        }
        // an empty server that is not joinable is still loading its map or world
        if (server.inGame()) {
            return server.onlineCount() > 0 ? State.RUNNING : State.STARTING;
        }
        return State.OPEN;
    }

    private GuiItem item(View view) {
        Material material = switch (view.state()) {
            case OPEN -> Material.LIME_CONCRETE;
            case RUNNING -> Material.ORANGE_CONCRETE;
            case STARTING -> Material.LIGHT_GRAY_CONCRETE;
        };
        List<Component> lore = new ArrayList<>();
        lore.add(Component.empty());
        lore.add(Messages.join(NamedTextColor.GRAY, "Status", Prefix.SEPARATOR, switch (view.state()) {
            case OPEN -> Messages.text("Wartet auf Spieler", NamedTextColor.GREEN);
            case RUNNING -> Messages.text("Läuft", NamedTextColor.GOLD);
            case STARTING -> Messages.text("Startet", NamedTextColor.GRAY);
        }));
        if (view.state() == State.OPEN) {
            lore.add(Messages.join(NamedTextColor.GRAY, "Spieler", Prefix.SEPARATOR, Messages.hl(view.players() + "/" + view.maxPlayers())));
        } else if (view.state() == State.RUNNING) {
            // during a round the slots include the spectators
            lore.add(Messages.join(NamedTextColor.GRAY, "Auf dem Server", Prefix.SEPARATOR, Messages.hl(view.players())));
        }
        if (view.map() != null) {
            lore.add(Messages.join(NamedTextColor.GRAY, "Map", Prefix.SEPARATOR, Messages.hl(view.map())));
        }
        if (!view.motd().isEmpty()) {
            lore.add(Messages.join(NamedTextColor.GRAY, "Info", Prefix.SEPARATOR, Messages.hl(view.motd())));
        }
        switch (view.state()) {
            case OPEN -> lore.addAll(List.of(Component.empty(), Messages.join(NamedTextColor.GRAY, "Klicke zum ", Messages.text("Beitreten", NamedTextColor.GREEN))));
            case RUNNING -> lore.addAll(List.of(Component.empty(), Messages.join(NamedTextColor.GRAY, "Klicke zum ", Messages.text("Zuschauen", NamedTextColor.GOLD))));
            case STARTING -> {
            }
        }

        ItemBuilder builder = new ItemBuilder(material, Math.clamp(view.players(), 1, 64))
                .setName(Messages.itemName(view.name(), GameMenu.SERVER_COLOR))
                .setLore(lore);
        return new GuiItem(builder.toItemStack(), event -> {
            if (event.getWhoClicked() instanceof Player player) {
                this.click(player, view);
            }
        });
    }

    private void click(Player player, View view) {
        switch (view.state()) {
            case STARTING -> player.sendMessage(Messages.error(QuickJoinService.PREFIX, "Dieser Server startet noch"));
            case RUNNING -> {
                player.closeInventory();
                this.plugin.getQuickJoin().leaveSilently(player);
                player.sendMessage(Messages.info(QuickJoinService.PREFIX, "Du schaust auf ", Messages.hl(view.name()), " zu"));
                UUID uniqueId = player.getUniqueId();
                CrimxAPI.get().async(() -> CrimxAPI.get().network().connect(uniqueId, view.name()));
            }
            case OPEN -> {
                player.closeInventory();
                UUID uniqueId = player.getUniqueId();
                CrimxAPI api = CrimxAPI.get();
                // like the queue: a party joins together, so only its leader can pick the server
                api.async(() -> api.parties().getParty(uniqueId)).thenAccept(party -> Bukkit.getScheduler().runTask(this.plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    if (party != null && !party.isLeader(uniqueId)) {
                        player.sendMessage(Messages.error(QuickJoinService.PREFIX, "Nur der Leader deiner Party kann einen Server wählen"));
                        return;
                    }
                    int size = party != null ? party.size() : 1;
                    if (view.maxPlayers() - view.players() < size) {
                        player.sendMessage(Messages.error(QuickJoinService.PREFIX, "Auf diesem Server ist nicht genug Platz"));
                        return;
                    }
                    this.plugin.getQuickJoin().leaveSilently(player);
                    player.sendMessage(Messages.info(QuickJoinService.PREFIX, "Du wirst mit ", Messages.hl(view.name()), " verbunden"));
                    api.async(() -> api.network().connect(uniqueId, view.name()));
                }));
            }
        }
    }
}
