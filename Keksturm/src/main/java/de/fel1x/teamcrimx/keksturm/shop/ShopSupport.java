package de.fel1x.teamcrimx.keksturm.shop;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.game.TeamColor;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import dev.triumphteam.gui.components.GuiAction;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemFlag;

/**
 * What all shop menus share: the layout with categories on top and a row of glass in the team color,
 * and the prices with discount.
 */
final class ShopSupport {

    /** first slot of the offers, below the categories and the glass row */
    static final int OFFERS_START = 18;
    static final int ROWS = 6;

    private ShopSupport() {
    }

    static Gui create(String title, TeamColor color) {
        Gui gui = Gui.gui().title(Component.text("● " + title)).rows(ROWS).disableAllInteractions().create();
        GuiItem glass = new GuiItem(new ItemBuilder(color.getGlassPane()).setName(Component.empty()).toItemStack());
        for (int slot = 9; slot < OFFERS_START; slot++) {
            gui.setItem(slot, glass);
        }
        return gui;
    }

    static GuiItem category(String name, Material icon, boolean selected, GuiAction<InventoryClickEvent> action) {
        return new GuiItem(new ItemBuilder(icon)
                .setName(Messages.itemName(name, selected ? NamedTextColor.GREEN : NamedTextColor.YELLOW))
                .addGlow(selected)
                .addFlags(ItemFlag.HIDE_ATTRIBUTES)
                .toItemStack(), action);
    }

    static Component priceLine(int price) {
        return Messages.join(NamedTextColor.GRAY, "Preis", Prefix.SEPARATOR, Messages.text(price + " Cookies", CookieItems.COOKIE_COLOR));
    }

    /** @return the trader price with the discount of the team */
    static int traderPrice(KtConfig config, KtTeam team, int price) {
        return team.getLevel(Upgrade.DISCOUNT) >= 1 ? discount(config, price) : price;
    }

    /** @return the price of the next level of an upgrade, -1 if the upgrade is complete */
    static int upgradePrice(KtConfig config, KtTeam team, Upgrade upgrade) {
        KtConfig.UpgradeSettings settings = config.getUpgrade(upgrade);
        int level = team.getLevel(upgrade) + 1;
        if (level > settings.maxLevel()) {
            return -1;
        }
        int price = settings.price(level, team.getMembers().size());
        return team.getLevel(Upgrade.DISCOUNT) >= 2 ? discount(config, price) : price;
    }

    private static int discount(KtConfig config, int price) {
        return Math.max(1, (int) Math.ceil(price * (100 - config.getDiscountPercent()) / 100.0));
    }
}
