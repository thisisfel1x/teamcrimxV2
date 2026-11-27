package de.fel1x.teamcrimx.bedwars.shop;

import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.bedwars.game.TeamColor;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The villager shop: categories in the first row, offers below. Switching the category only
 * redraws the offer slots. The display items are built once per team color and every player keeps
 * their shop inventory for the whole round.
 */
public final class ShopGui {

    private static final Component PREFIX = Prefix.of("Shop", NamedTextColor.GOLD);
    private static final ItemStack EMPTY = new ItemStack(Material.AIR);

    private final Map<TeamColor, Map<ShopCategory, List<ItemStack>>> displays = new EnumMap<>(TeamColor.class);
    private final Map<UUID, Gui> guis = new HashMap<>();

    public void open(Player player, BedWarsTeam team) {
        Gui gui = this.guis.computeIfAbsent(player.getUniqueId(), key -> this.create(player, team));
        this.show(gui, player, team, ShopCategory.BLOCKS);
        gui.open(player);
    }

    public void remove(Player player) {
        this.guis.remove(player.getUniqueId());
    }

    private Gui create(Player player, BedWarsTeam team) {
        Gui gui = Gui.gui().title(Component.text("● Shop")).rows(3).disableAllInteractions().create();
        ShopCategory[] categories = ShopCategory.values();
        for (int i = 0; i < categories.length; i++) {
            ShopCategory category = categories[i];
            gui.setItem(i, new GuiItem(new ItemBuilder(category.getIcon())
                    .setName(Messages.itemName(category.getDisplayName(), NamedTextColor.YELLOW))
                    .addFlags(ItemFlag.HIDE_ATTRIBUTES)
                    .toItemStack(), event -> this.show(gui, player, team, category)));
        }
        return gui;
    }

    private void show(Gui gui, Player player, BedWarsTeam team, ShopCategory category) {
        List<ShopItem> offers = ShopCatalog.items(category);
        List<ItemStack> displays = this.displays.computeIfAbsent(team.getColor(), key -> new EnumMap<>(ShopCategory.class))
                .computeIfAbsent(category, key -> offers.stream().map(offer -> display(offer, team.getColor())).toList());

        for (int slot = 9; slot < 27; slot++) {
            int index = slot - 9;
            if (index >= offers.size()) {
                gui.updateItem(slot, EMPTY);
                continue;
            }
            ShopItem offer = offers.get(index);
            gui.updateItem(slot, new GuiItem(displays.get(index), event -> buy(player, team, offer, event)));
        }
    }

    private static ItemStack display(ShopItem offer, TeamColor color) {
        ItemBuilder builder = new ItemBuilder(offer.item().apply(color))
                .addLoreLine(Component.empty())
                .addLoreLine(Messages.join(NamedTextColor.GRAY, "Preis", Prefix.SEPARATOR,
                        Messages.text(offer.price() + " " + offer.currency().getDisplayName(), offer.currency().getColor())));
        if (offer.bulk()) {
            builder.addLoreLine(Messages.join(NamedTextColor.GRAY, Messages.hl("Shift-Klick"), " kauft einen Stack"));
        }
        return builder.addFlags(ItemFlag.HIDE_ATTRIBUTES).toItemStack();
    }

    private static void buy(Player player, BedWarsTeam team, ShopItem offer, InventoryClickEvent event) {
        ItemStack bundle = offer.item().apply(team.getColor());
        int bundles = 1;
        if (event.isShiftClick() && offer.bulk()) {
            int affordable = Currency.count(player, offer.currency()) / offer.price();
            int perStack = Math.max(1, bundle.getMaxStackSize() / bundle.getAmount());
            bundles = Math.max(1, Math.min(affordable, perStack));
        }

        int cost = offer.price() * bundles;
        if (Currency.count(player, offer.currency()) < cost) {
            player.sendMessage(Messages.error(PREFIX, "Du hast nicht genug ",
                    Messages.text(offer.currency().getDisplayName(), offer.currency().getColor())));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }

        Currency.remove(player, offer.currency(), cost);
        give(player, bundle);
        for (int i = 1; i < bundles; i++) {
            give(player, offer.item().apply(team.getColor()));
        }
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1f, 1f);
    }

    // armor goes onto the body, everything else into the inventory
    private static void give(Player player, ItemStack item) {
        PlayerInventory inventory = player.getInventory();
        EquipmentSlot slot = switch (item.getType()) {
            case LEATHER_HELMET -> EquipmentSlot.HEAD;
            case CHAINMAIL_CHESTPLATE -> EquipmentSlot.CHEST;
            case LEATHER_LEGGINGS -> EquipmentSlot.LEGS;
            case LEATHER_BOOTS -> EquipmentSlot.FEET;
            default -> null;
        };
        // a new chestplate replaces the old one (it is an upgrade); leather only fills free slots
        if (slot != null && (inventory.getItem(slot).getType().isAir() || slot == EquipmentSlot.CHEST)) {
            inventory.setItem(slot, item);
            return;
        }
        inventory.addItem(item).values().forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
    }
}
