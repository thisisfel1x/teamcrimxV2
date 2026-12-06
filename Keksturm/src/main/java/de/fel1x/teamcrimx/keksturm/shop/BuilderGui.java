package de.fel1x.teamcrimx.keksturm.shop;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.config.Names;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.economy.Payment;
import de.fel1x.teamcrimx.keksturm.event.ProgressType;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.tower.Tower;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The builder: takes cookies for tower blocks, the apprentice builds them. The amount is chosen in
 * steps; the last button pays everything that is still missing.
 */
public final class BuilderGui {

    private static final int INFO_SLOT = 4;
    private static final int[] AMOUNTS = {1, 5, 10, 25, 50};
    private static final int FIRST_AMOUNT_SLOT = 10;
    private static final int ALL_SLOT = 16;

    private final KtMatch match;
    private final Map<UUID, Gui> guis = new HashMap<>();

    public BuilderGui(KtMatch match) {
        this.match = match;
    }

    public void open(Player player, KtTeam team) {
        Tower tower = team.getTower();
        if (tower == null) {
            return;
        }
        Gui gui = this.guis.computeIfAbsent(player.getUniqueId(), key -> {
            Gui created = Gui.gui().title(Component.text("● " + Names.builder())).rows(3).disableAllInteractions().create();
            created.getFiller().fill(new GuiItem(new ItemBuilder(team.getColor().getGlassPane()).setName(Component.empty()).toItemStack()));
            return created;
        });
        this.update(gui, player, team, tower);
        gui.open(player);
    }

    public void remove(Player player) {
        this.guis.remove(player.getUniqueId());
    }

    private void update(Gui gui, Player player, KtTeam team, Tower tower) {
        gui.updateItem(INFO_SLOT, new GuiItem(new ItemBuilder(CookieItems.getBlockMaterial())
                .setName(Messages.itemName("Euer Turm", team.getColor().getTextColor()))
                .setLore(Messages.join(NamedTextColor.GRAY, "Fortschritt", Prefix.SEPARATOR, Messages.hl(tower.getPercent() + "%")),
                        Messages.join(NamedTextColor.GRAY, "Blöcke", Prefix.SEPARATOR, Messages.hl(tower.getFilled() + "/" + tower.size())),
                        Messages.join(NamedTextColor.GRAY, "Bezahlt, noch nicht gebaut", Prefix.SEPARATOR, Messages.hl(tower.getCredit())),
                        Messages.join(NamedTextColor.GRAY, "Preis pro Block", Prefix.SEPARATOR,
                                Messages.text(tower.getPricePerBlock() + " Cookies", CookieItems.COOKIE_COLOR)))
                .toItemStack()));

        for (int i = 0; i < AMOUNTS.length; i++) {
            int amount = AMOUNTS[i];
            gui.updateItem(FIRST_AMOUNT_SLOT + i, this.button(player, team, tower, gui, amount,
                    Messages.itemName(amount == 1 ? "1 Block bezahlen" : amount + " Blöcke bezahlen", NamedTextColor.YELLOW),
                    Math.min(amount, 64)));
        }
        gui.updateItem(ALL_SLOT, this.button(player, team, tower, gui, Integer.MAX_VALUE,
                Messages.itemName("Alle fehlenden Blöcke bezahlen", NamedTextColor.GREEN), 1));
    }

    private GuiItem button(Player player, KtTeam team, Tower tower, Gui gui, int amount, Component name, int stackSize) {
        int blocks = Math.min(amount, tower.getPayable());
        return new GuiItem(new ItemBuilder(amount == Integer.MAX_VALUE ? Material.EMERALD : Material.BRICK, Math.max(1, stackSize))
                .setName(name)
                .setLore(blocks > 0 ? ShopSupport.priceLine(blocks * tower.getPricePerBlock())
                        : Messages.item("Alle Blöcke sind bezahlt", NamedTextColor.GREEN))
                .toItemStack(), event -> {
            this.pay(player, team, tower, amount);
            this.update(gui, player, team, tower);
        });
    }

    private void pay(Player player, KtTeam team, Tower tower, int amount) {
        int blocks = Math.min(amount, tower.getPayable());
        if (blocks <= 0) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Alle fehlenden Blöcke sind schon bezahlt"));
            return;
        }
        if (!Payment.payOrTell(player, team, blocks * tower.getPricePerBlock())) {
            return;
        }
        tower.addCredit(blocks);
        Component message = Messages.info(Keksturm.PREFIX, player.displayName(), " hat ", Messages.hl(blocks == 1 ? "einen Turmblock" : blocks + " Turmblöcke"),
                " bezahlt");
        team.audience().sendMessage(message);
        this.match.getProgress().add(player, ProgressType.TOWER_PAID, blocks);
    }
}
