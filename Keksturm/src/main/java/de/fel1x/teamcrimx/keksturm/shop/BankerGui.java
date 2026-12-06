package de.fel1x.teamcrimx.keksturm.shop;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.event.ProgressType;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The banker: cookies on the team account are safe and every shop can use them. There is no way back
 * into the inventory.
 */
public final class BankerGui {

    private static final int DEPOSIT_SLOT = 11;
    private static final int INFO_SLOT = 13;
    private static final int BLOCKS_SLOT = 15;

    private final KtMatch match;
    private final Map<UUID, Gui> guis = new HashMap<>();

    public BankerGui(KtMatch match) {
        this.match = match;
    }

    public void open(Player player, KtTeam team) {
        Gui gui = this.guis.computeIfAbsent(player.getUniqueId(), key -> {
            Gui created = Gui.gui().title(Component.text("● Bankier")).rows(3).disableAllInteractions().create();
            created.getFiller().fill(new GuiItem(new ItemBuilder(team.getColor().getGlassPane()).setName(Component.empty()).toItemStack()));
            return created;
        });
        this.update(gui, player, team);
        gui.open(player);
    }

    public void remove(Player player) {
        this.guis.remove(player.getUniqueId());
    }

    private void update(Gui gui, Player player, KtTeam team) {
        gui.updateItem(DEPOSIT_SLOT, new GuiItem(new ItemBuilder(Material.COOKIE)
                .setName(Messages.itemName("Alle Cookies einzahlen", NamedTextColor.GREEN))
                .setLore(Messages.join(NamedTextColor.GRAY, "Im Inventar", Prefix.SEPARATOR,
                        Messages.text(CookieItems.countCookies(player) + " Cookies", CookieItems.COOKIE_COLOR)))
                .toItemStack(), event -> {
            this.deposit(player, team);
            this.update(gui, player, team);
        }));
        gui.updateItem(INFO_SLOT, new GuiItem(new ItemBuilder(Material.GOLD_INGOT)
                .setName(Messages.itemName("Teamkonto", NamedTextColor.GOLD))
                .setLore(Messages.join(NamedTextColor.GRAY, "Guthaben", Prefix.SEPARATOR,
                        Messages.text(team.getAccount() + " Cookies", CookieItems.COOKIE_COLOR)))
                .toItemStack()));
        gui.updateItem(BLOCKS_SLOT, new GuiItem(new ItemBuilder(CookieItems.getBlockMaterial())
                .setName(Messages.itemName("Cookie-Blöcke einzahlen", NamedTextColor.GREEN))
                .setLore(Messages.join(NamedTextColor.GRAY, "Wert", Prefix.SEPARATOR,
                                Messages.text(this.match.getKtConfig().getCookieBlockValue() + " Cookies pro Block", CookieItems.COOKIE_COLOR)),
                        Messages.join(NamedTextColor.GRAY, "Im Inventar", Prefix.SEPARATOR, Messages.hl(CookieItems.countBlocks(player))))
                .toItemStack(), event -> {
            this.depositBlocks(player, team);
            this.update(gui, player, team);
        }));
    }

    /**
     * Puts all cookies of the inventory onto the team account.
     */
    public void deposit(Player player, KtTeam team) {
        int cookies = CookieItems.countCookies(player);
        if (cookies <= 0) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Du hast keine Cookies dabei"));
            return;
        }
        CookieItems.removeCookies(player, cookies);
        team.deposit(cookies);
        player.sendMessage(Messages.info(Keksturm.PREFIX, Messages.hl(cookies + " Cookies"), " eingezahlt, auf dem Teamkonto sind nun ",
                Messages.hl(team.getAccount() + " Cookies")));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.4f);
        this.match.getProgress().add(player, ProgressType.DEPOSIT, cookies);
    }

    private void depositBlocks(Player player, KtTeam team) {
        int blocks = CookieItems.countBlocks(player);
        if (blocks <= 0) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Du hast keine Cookie-Blöcke dabei"));
            return;
        }
        int cookies = blocks * this.match.getKtConfig().getCookieBlockValue();
        CookieItems.removeBlocks(player, blocks);
        team.deposit(cookies);
        player.sendMessage(Messages.info(Keksturm.PREFIX, Messages.hl(blocks), blocks == 1 ? " Cookie-Block" : " Cookie-Blöcke",
                " für ", Messages.hl(cookies + " Cookies"), " eingezahlt"));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.4f);
        this.match.getProgress().add(player, ProgressType.DEPOSIT, cookies);
    }
}
