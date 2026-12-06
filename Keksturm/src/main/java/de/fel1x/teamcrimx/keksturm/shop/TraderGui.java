package de.fel1x.teamcrimx.keksturm.shop;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.economy.Payment;
import de.fel1x.teamcrimx.keksturm.event.ProgressType;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.machine.MachineType;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The trader: items in categories, the machines and selling cookie blocks. Every player keeps
 * their menu for the round; switching the category only redraws the offer slots.
 */
public final class TraderGui {

    private static final int SELL_SLOT = 8;
    private static final int BULK_AMOUNT = 16;

    private final KtMatch match;
    private final KtConfig config;
    private final Map<UUID, Gui> guis = new HashMap<>();
    private final Map<UUID, TraderItem.Category> selected = new HashMap<>();

    public TraderGui(KtMatch match) {
        this.match = match;
        this.config = match.getKtConfig();
    }

    public void open(Player player, KtTeam team) {
        Gui gui = this.guis.computeIfAbsent(player.getUniqueId(), key -> ShopSupport.create("Händler", team.getColor()));
        this.show(gui, player, team, this.selected.getOrDefault(player.getUniqueId(), TraderItem.Category.COMBAT));
        gui.open(player);
    }

    public void remove(Player player) {
        this.guis.remove(player.getUniqueId());
        this.selected.remove(player.getUniqueId());
    }

    private void show(Gui gui, Player player, KtTeam team, TraderItem.Category category) {
        this.selected.put(player.getUniqueId(), category);
        TraderItem.Category[] categories = TraderItem.Category.values();
        for (int i = 0; i < categories.length; i++) {
            TraderItem.Category entry = categories[i];
            gui.updateItem(i, ShopSupport.category(entry.getDisplayName(), entry.getIcon(), entry == category,
                    event -> this.show(gui, player, team, entry)));
        }
        gui.updateItem(SELL_SLOT, new GuiItem(new ItemBuilder(CookieItems.getBlockMaterial())
                .setName(Messages.itemName("Cookie-Block verkaufen", NamedTextColor.GREEN))
                .setLore(Messages.join(NamedTextColor.GRAY, "Wert", Prefix.SEPARATOR,
                                Messages.text(this.config.getCookieBlockValue() + " Cookies", CookieItems.COOKIE_COLOR)),
                        Messages.join(NamedTextColor.GRAY, Messages.hl("Shift-Klick"), " verkauft alle"))
                .toItemStack(), event -> this.sell(player, event.isShiftClick())));

        boolean descriptions = this.descriptions(player);
        int slot = ShopSupport.OFFERS_START;
        if (category == TraderItem.Category.MACHINES) {
            for (MachineType type : MachineType.values()) {
                gui.updateItem(slot++, new GuiItem(this.machineDisplay(team, type, descriptions),
                        event -> this.buyMachine(gui, player, team, type)));
            }
        } else {
            for (TraderItem item : TraderItem.values()) {
                if (item.getCategory() == category) {
                    gui.updateItem(slot++, new GuiItem(this.itemDisplay(team, item, descriptions),
                            event -> this.buy(player, team, item, event)));
                }
            }
        }
        while (slot < ShopSupport.ROWS * 9) {
            gui.removeItem(slot++);
        }
    }

    private boolean descriptions(Player player) {
        KtPlayer ktPlayer = this.match.getGame().get(player);
        return ktPlayer == null || ktPlayer.hasDescriptions();
    }

    private ItemStack itemDisplay(KtTeam team, TraderItem item, boolean descriptions) {
        ItemBuilder builder = new ItemBuilder(item.create(team.getColor(), this.config.getItemSettings()));
        if (descriptions && !item.getDescription().isEmpty()) {
            builder.setLore(Messages.item(item.getDescription(), NamedTextColor.GRAY));
        } else {
            builder.setLore(List.of());
        }
        builder.addLoreLine(Component.empty())
                .addLoreLine(ShopSupport.priceLine(ShopSupport.traderPrice(this.config, team, this.config.getTraderPrice(item))));
        if (item.isStackable()) {
            builder.addLoreLine(Messages.join(NamedTextColor.GRAY, Messages.hl("Shift-Klick"), " kauft " + BULK_AMOUNT + " Stück"));
        }
        return builder.addFlags(ItemFlag.HIDE_ATTRIBUTES).toItemStack();
    }

    private ItemStack machineDisplay(KtTeam team, MachineType type, boolean descriptions) {
        KtConfig.MachineSettings settings = this.config.getMachine(type);
        ItemBuilder builder = new ItemBuilder(this.match.getMachineManager().createItem(type));
        if (!descriptions) {
            builder.setLore(List.of());
        }
        return builder.addLoreLine(Component.empty())
                .addLoreLine(ShopSupport.priceLine(ShopSupport.traderPrice(this.config, team, settings.price())))
                .addLoreLine(Messages.join(NamedTextColor.GRAY, "Gekauft", Prefix.SEPARATOR,
                        Messages.hl(team.getMachinesBought(type) + "/" + settings.limit())))
                .addFlags(ItemFlag.HIDE_ATTRIBUTES)
                .toItemStack();
    }

    // ---------------------------------------------------------------- buying

    private void buy(Player player, KtTeam team, TraderItem item, InventoryClickEvent event) {
        int amount = event.isShiftClick() && item.isStackable() ? BULK_AMOUNT : 1;
        int price = ShopSupport.traderPrice(this.config, team, this.config.getTraderPrice(item)) * amount;
        if (!Payment.payOrTell(player, team, price)) {
            return;
        }
        ItemStack bought = item.create(team.getColor(), this.config.getItemSettings());
        if (bought.getType() == Material.CHAINMAIL_CHESTPLATE) {
            ItemStack old = player.getInventory().getItem(EquipmentSlot.CHEST);
            player.getInventory().setItem(EquipmentSlot.CHEST, bought);
            if (!old.isEmpty()) {
                CookieItems.give(player, old);
            }
        } else {
            for (int i = 0; i < amount; i++) {
                CookieItems.give(player, bought.clone());
            }
        }
        this.match.getProgress().add(player, ProgressType.ITEM_BOUGHT, 1);
    }

    private void buyMachine(Gui gui, Player player, KtTeam team, MachineType type) {
        KtConfig.MachineSettings settings = this.config.getMachine(type);
        if (team.getMachinesBought(type) >= settings.limit()) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Dein Team hat schon ", Messages.hl(settings.limit() + "x " + type.getDisplayName()),
                    " gekauft"));
            return;
        }
        if (!Payment.payOrTell(player, team, ShopSupport.traderPrice(this.config, team, settings.price()))) {
            return;
        }
        team.addMachineBought(type);
        CookieItems.give(player, this.match.getMachineManager().createItem(type));
        player.sendMessage(Messages.info(Keksturm.PREFIX, "Setze die Maschine mit Rechtsklick auf eine Maschinenfläche deiner Basis"));
        this.match.getProgress().add(player, ProgressType.ITEM_BOUGHT, 1);
        this.show(gui, player, team, TraderItem.Category.MACHINES);
    }

    private void sell(Player player, boolean all) {
        int blocks = CookieItems.countBlocks(player);
        if (blocks <= 0) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Du hast keine Cookie-Blöcke"));
            return;
        }
        int sold = all ? blocks : 1;
        CookieItems.removeBlocks(player, sold);
        CookieItems.giveCookies(player, sold * this.config.getCookieBlockValue());
        player.sendMessage(Messages.info(Keksturm.PREFIX, Messages.hl(sold), sold == 1 ? " Cookie-Block verkauft" : " Cookie-Blöcke verkauft"));
    }
}
