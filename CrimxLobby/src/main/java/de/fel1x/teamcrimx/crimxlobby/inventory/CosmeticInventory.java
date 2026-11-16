package de.fel1x.teamcrimx.crimxlobby.inventory;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.cosmetic.CosmeticCategory;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.util.LobbyTextures;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.CosmeticIcons;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.CosmeticManager;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.CosmeticRegistry;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.InventoryCosmetic;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.Heads;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import dev.triumphteam.gui.guis.PaginatedGui;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * "Dein Inventar" (owned cosmetics) and the coin shop of the shop NPC.
 * <p>
 * Ownership and selection come from the {@link CosmeticManager} cache, icons are built once per
 * cosmetic - opening and browsing these inventories never touches the database.
 */
public final class CosmeticInventory {

    private static final int[] CATEGORY_COLUMNS = {2, 3, 5, 7, 8};

    private static final ItemStack REMOVE_ALL = new ItemBuilder(Material.BARRIER)
            .setName(Messages.itemName("Entferne alle Cosmetics", NamedTextColor.RED)).toItemStack();
    private static final ItemStack OFFERS = ItemBuilder.skull(LobbyTextures.OFFERS)
            .setName(Messages.itemName("Angebote", NamedTextColor.DARK_PURPLE))
            .setLore(Messages.item("Aktuell gibt es keine Angebote", NamedTextColor.GRAY)).toItemStack();
    private static final ItemStack CANCEL = new ItemBuilder(Material.RED_DYE)
            .setName(Messages.itemName("Abbrechen", NamedTextColor.RED)).toItemStack();
    private static final ItemStack BUY = new ItemBuilder(Material.GREEN_DYE)
            .setName(Messages.itemName("Kaufen", NamedTextColor.GREEN)).toItemStack();

    private final CrimxLobby plugin;
    private final CosmeticManager cosmetics;
    private final Map<CosmeticRegistry, ItemStack> icons = new EnumMap<>(CosmeticRegistry.class);

    public CosmeticInventory(CrimxLobby plugin) {
        this.plugin = plugin;
        this.cosmetics = plugin.getCosmetics();
    }

    // ---------------------------------------------------------------- owned cosmetics

    public void openOwned(Player player) {
        if (!this.checkLoaded(player)) {
            return;
        }

        PaginatedGui gui = this.createFramed("● Deine Cosmetics");
        this.setCategories(gui, category -> this.showOwned(gui, player, category));

        gui.setItem(6, 1, new GuiItem(REMOVE_ALL, event -> {
            player.closeInventory();
            for (CosmeticCategory category : CosmeticCategory.values()) {
                this.cosmetics.deselect(player, category);
            }
        }));

        int column = 3;
        for (CosmeticCategory category : CosmeticCategory.values()) {
            if (this.cosmetics.getSelected(player, category) == null) {
                continue;
            }
            gui.setItem(6, column++, new GuiItem(ItemBuilder.skull(Heads.OAK_X)
                    .setName(Component.text().append(Prefix.BULLET).append(Messages.join(NamedTextColor.GRAY,
                            category.getPlainName(), Messages.text(" » ", NamedTextColor.DARK_GRAY),
                            Messages.text("aktiv", NamedTextColor.GREEN))).build())
                    .setLore(Component.empty(), Messages.item("Klicke zum Ausziehen", NamedTextColor.RED), Component.empty())
                    .toItemStack(), event -> {
                player.closeInventory();
                this.cosmetics.deselect(player, category);
            }));
        }

        this.showOwned(gui, player, null);
        gui.open(player);
    }

    private void showOwned(PaginatedGui gui, Player player, @Nullable CosmeticCategory category) {
        gui.clearPageItems();
        for (CosmeticRegistry cosmetic : CosmeticRegistry.values()) {
            if ((category != null && cosmetic.getCosmeticCategory() != category) || !this.cosmetics.owns(player, cosmetic)) {
                continue;
            }
            gui.addItem(new GuiItem(this.icon(cosmetic), event -> {
                player.closeInventory();
                this.cosmetics.select(player, cosmetic);
            }));
        }
        gui.update();
    }

    // ---------------------------------------------------------------- shop

    public void openShop(Player player) {
        if (!this.checkLoaded(player)) {
            return;
        }

        PaginatedGui gui = this.createFramed("● Coinshop");
        ShopView view = new ShopView();

        this.setCategories(gui, category -> {
            view.category = category;
            this.showShop(gui, player, view);
        });
        gui.setItem(6, 1, new GuiItem(OFFERS));
        this.setSortingItem(gui, player, view);

        this.showShop(gui, player, view);
        gui.open(player);
    }

    private void setSortingItem(PaginatedGui gui, Player player, ShopView view) {
        ItemStack item = new ItemBuilder(Material.PAPER)
                .setName(Messages.itemName("Sortierung", NamedTextColor.GREEN))
                .setLore(sortingLine("Alle", !view.onlyMissing), sortingLine("Nicht gekauft", view.onlyMissing))
                .toItemStack();
        gui.updateItem(6, 2, new GuiItem(item, event -> {
            view.onlyMissing = !view.onlyMissing;
            this.setSortingItem(gui, player, view);
            this.showShop(gui, player, view);
        }));
    }

    private static Component sortingLine(String name, boolean active) {
        return Messages.item((active ? "» " : "") + name, active ? NamedTextColor.GREEN : NamedTextColor.GRAY);
    }

    private void showShop(PaginatedGui gui, Player player, ShopView view) {
        gui.clearPageItems();
        for (CosmeticRegistry cosmetic : CosmeticRegistry.values()) {
            InventoryCosmetic info = cosmetic.descriptor();
            boolean owned = this.cosmetics.owns(player, cosmetic);
            if ((view.category != null && cosmetic.getCosmeticCategory() != view.category)
                    || (owned && view.onlyMissing) || !info.canBeBoughtInItemShop() || info.getCost() < 0) {
                continue;
            }

            ItemStack item = new ItemBuilder(this.icon(cosmetic).clone())
                    .setName(Component.text().append(info.getDisplayName()).append(Prefix.SEPARATOR)
                            .append(Component.text(owned ? "gekauft" : "nicht gekauft",
                                    owned ? NamedTextColor.GREEN : NamedTextColor.RED)).build())
                    .addLoreLine(Messages.join(NamedTextColor.GRAY, "Kosten: ", Messages.hl(info.getCost() + " Coins")))
                    .toItemStack();

            gui.addItem(new GuiItem(item, event -> {
                if (owned) {
                    player.closeInventory();
                    this.cosmetics.select(player, cosmetic);
                } else {
                    this.openConfirm(player, cosmetic);
                }
            }));
        }
        gui.update();
    }

    private void openConfirm(Player player, CosmeticRegistry cosmetic) {
        InventoryCosmetic info = cosmetic.descriptor();
        Gui gui = Gui.gui().title(Component.text("● Kaufbestätigung")).rows(3).disableAllInteractions().create();
        gui.getFiller().fill(Guis.filler());

        gui.setItem(2, 5, new GuiItem(new ItemBuilder(this.icon(cosmetic).clone())
                .addLoreLine(Messages.join(NamedTextColor.GRAY, "Kosten: ", Messages.hl(info.getCost() + " Coins")))
                .toItemStack()));
        gui.setItem(2, 3, new GuiItem(BUY, event -> {
            player.closeInventory();
            this.buy(player, cosmetic, info.getCost());
        }));
        gui.setItem(2, 7, new GuiItem(CANCEL, event -> this.openShop(player)));
        gui.open(player);
    }

    private void buy(Player player, CosmeticRegistry cosmetic, int cost) {
        if (this.cosmetics.owns(player, cosmetic)) {
            return;
        }

        // removing the coins fails atomically if the balance is too low - no double spending
        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> CrimxAPI.get().coins().remove(uniqueId, cost), balance -> {
            if (balance.isEmpty()) {
                player.showTitle(Title.title(Component.text("Ups...", NamedTextColor.RED),
                        Component.text("Du hast nicht genügend Coins", NamedTextColor.GRAY)));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                return;
            }

            this.cosmetics.unlock(player, cosmetic);
            player.showTitle(Title.title(Component.text("Glückwunsch!", NamedTextColor.GREEN),
                    Component.text("Cosmetic erfolgreich erhalten", NamedTextColor.GRAY)));
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 0.5f);
        });
    }

    // ---------------------------------------------------------------- helper

    private boolean checkLoaded(Player player) {
        if (this.cosmetics.isLoaded(player)) {
            return true;
        }
        player.sendMessage(Messages.error(Prefix.LOBBY, "Deine Cosmetics werden noch geladen"));
        return false;
    }

    private PaginatedGui createFramed(String title) {
        PaginatedGui gui = Gui.paginated().title(Component.text(title)).rows(6)
                .pageSize(Guis.CONTENT_SIZE).disableAllInteractions().create();
        Guis.frame(gui);
        Guis.pageArrows(gui);
        return gui;
    }

    private void setCategories(PaginatedGui gui, java.util.function.Consumer<CosmeticCategory> onSelect) {
        CosmeticCategory[] categories = CosmeticCategory.values();
        for (int i = 0; i < categories.length && i < CATEGORY_COLUMNS.length; i++) {
            CosmeticCategory category = categories[i];
            gui.setItem(1, CATEGORY_COLUMNS[i], new GuiItem(CosmeticIcons.of(category), event -> onSelect.accept(category)));
        }
    }

    private ItemStack icon(CosmeticRegistry cosmetic) {
        return this.icons.computeIfAbsent(cosmetic, key -> {
            InventoryCosmetic info = key.descriptor();
            return new ItemBuilder(info.getDisplayMaterial())
                    .setName(info.getDisplayName())
                    .setLore(info.getDescription())
                    .toItemStack();
        });
    }

    private static final class ShopView {
        private @Nullable CosmeticCategory category;
        private boolean onlyMissing;
    }
}
