package de.fel1x.teamcrimx.crimxlobby.npc;

import de.fel1x.teamcrimx.crimxapi.match.MatchInfo;
import de.fel1x.teamcrimx.crimxapi.match.MatchState;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * The menu of a game NPC: one item per variant with the players waiting for it and the rounds
 * running. Left click joins the queue, right click opens the {@link ServerMenu} of the variant.
 * Admins with {@code <game>.start.test} get a second copy of the menu in which shift click starts a
 * test round ({@link TestRoundService}). Both copies are shared; only items whose text changed are replaced.
 */
public final class GameMenu {

    static final TextColor SERVER_COLOR = TextColor.color(0x4995FB);
    private static final TextColor QUICK_JOIN_COLOR = TextColor.color(0x6D66F8);

    /**
     * A variant in the menu.
     *
     * @param icon      the item without name and lore
     * @param details   fixed lore lines (team size, ...)
     */
    public record Option(QuickJoinVariant variant, int row, int column, Supplier<ItemBuilder> icon, List<Component> details) {
    }

    private final CrimxLobby plugin;
    private final Gui gui;
    private final Gui adminGui;
    private final List<Option> options;
    private final Map<String, ServerMenu> serverMenus = new HashMap<>();
    private final Map<Option, List<Component>> shown = new HashMap<>();
    private final Map<Option, List<Component>> shownAdmin = new HashMap<>();

    public GameMenu(CrimxLobby plugin, String title, List<Option> options) {
        this.plugin = plugin;
        this.options = List.copyOf(options);
        this.gui = createGui(title);
        this.adminGui = createGui(title);
        for (Option option : this.options) {
            this.serverMenus.put(option.variant().id(), new ServerMenu(plugin, option.variant(), this::open));
        }
        this.refresh();
    }

    /**
     * Options for sizes ({@code <teams>x<players>}) read from the start property {@code propertyKey},
     * centered in the middle row.
     */
    public static List<Option> sizeOptions(List<QuickJoinVariant> variants, String propertyKey, Material soloIcon, Material teamIcon) {
        List<Option> options = new ArrayList<>();
        int column = 5 - variants.size() / 2;
        for (QuickJoinVariant variant : variants) {
            String[] split = variant.startProperties().get(propertyKey).toString().split("x");
            int teams = Integer.parseInt(split[0]);
            int players = Integer.parseInt(split[1]);
            Material icon = players > 1 ? teamIcon : soloIcon;
            options.add(new Option(variant, 2, column++, () -> new ItemBuilder(icon, Math.min(teams, 64)),
                    List.of(Messages.join(NamedTextColor.GRAY, Messages.hl(teams), " Teams", Prefix.SEPARATOR,
                            Messages.hl(players), players == 1 ? " Spieler" : " Spieler pro Team"))));
            if (column == 5 && variants.size() % 2 == 0) {
                column++; // keep the middle slot free for an even number of sizes
            }
        }
        return options;
    }

    private static Gui createGui(String title) {
        Gui gui = Gui.gui().title(Component.text("● " + title)).rows(3).disableAllInteractions().create();
        gui.getFiller().fill(new GuiItem(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName(Component.empty()).toItemStack()));
        return gui;
    }

    public void open(Player player) {
        this.refresh();
        boolean admin = !this.options.isEmpty() && TestRoundService.mayStart(player, this.options.getFirst().variant());
        (admin ? this.adminGui : this.gui).open(player);
    }

    /** Updates the counts of the menu and of the server menus that somebody looks at */
    public void tick() {
        if (!this.gui.getInventory().getViewers().isEmpty() || !this.adminGui.getInventory().getViewers().isEmpty()) {
            this.refresh();
        }
        this.serverMenus.values().forEach(ServerMenu::tick);
    }

    private void refresh() {
        for (Option option : this.options) {
            QuickJoinVariant variant = option.variant();
            List<MatchInfo> rounds = this.plugin.getServiceCache().getMatches(variant);
            long running = rounds.stream().filter(round -> round.state() == MatchState.RUNNING).count();
            long open = rounds.stream().filter(round -> round.state() == MatchState.WAITING).count();
            int waiting = this.plugin.getQuickJoin().getWaiting(variant);

            List<Component> lore = new ArrayList<>();
            lore.add(Component.empty());
            lore.addAll(option.details());
            lore.add(Messages.join(NamedTextColor.GRAY, "Wartend", Prefix.SEPARATOR, Messages.text(waiting, waiting > 0 ? NamedTextColor.GREEN : NamedTextColor.YELLOW)));
            lore.add(Messages.join(NamedTextColor.GRAY, "Runden", Prefix.SEPARATOR, Messages.hl(running), " laufen",
                    Prefix.SEPARATOR, Messages.hl(open), " offen"));
            lore.add(Component.empty());
            lore.add(Messages.join(NamedTextColor.GRAY, "Linksklick ", Messages.text("» ", NamedTextColor.DARK_GRAY),
                    Messages.text("Schnellsuche", QUICK_JOIN_COLOR)));
            lore.add(Messages.join(NamedTextColor.GRAY, "Rechtsklick ", Messages.text("» ", NamedTextColor.DARK_GRAY),
                    Messages.text("Server und Zuschauen", SERVER_COLOR)));

            if (!Objects.equals(this.shown.get(option), lore)) {
                this.shown.put(option, lore);
                this.gui.updateItem(option.row(), option.column(), this.item(option, lore, false));
            }
            List<Component> adminLore = new ArrayList<>(lore);
            adminLore.add(Messages.join(NamedTextColor.GRAY, "Shift-Klick ", Messages.text("» ", NamedTextColor.DARK_GRAY),
                    Messages.text("Testrunde allein", NamedTextColor.GOLD)));
            if (!Objects.equals(this.shownAdmin.get(option), adminLore)) {
                this.shownAdmin.put(option, adminLore);
                this.adminGui.updateItem(option.row(), option.column(), this.item(option, adminLore, true));
            }
        }
    }

    private GuiItem item(Option option, List<Component> lore, boolean admin) {
        QuickJoinVariant variant = option.variant();
        return new GuiItem(option.icon().get()
                .setName(Messages.join(NamedTextColor.GRAY, "Spiele ", Messages.text(variant.displayName(), SERVER_COLOR)))
                .setLore(lore).toItemStack(), event -> {
            if (!(event.getWhoClicked() instanceof Player player)) {
                return;
            }
            if (admin && event.isShiftClick()) {
                player.closeInventory();
                this.plugin.getTestRounds().start(player, variant);
            } else if (event.isRightClick()) {
                this.serverMenus.get(variant.id()).open(player);
            } else {
                player.closeInventory();
                this.plugin.getQuickJoin().request(player, variant);
            }
        });
    }
}
