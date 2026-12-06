package de.fel1x.teamcrimx.keksturm.shop;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.economy.Payment;
import de.fel1x.teamcrimx.keksturm.event.ProgressType;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.upgrade.Upgrade;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The witch: team upgrades in three categories (general, tower, base).
 */
public final class WitchGui {

    private final KtMatch match;
    private final KtConfig config;
    private final Map<UUID, Gui> guis = new HashMap<>();
    private final Map<UUID, Upgrade.Category> selected = new HashMap<>();

    public WitchGui(KtMatch match) {
        this.match = match;
        this.config = match.getKtConfig();
    }

    public void open(Player player, KtTeam team) {
        Gui gui = this.guis.computeIfAbsent(player.getUniqueId(), key -> ShopSupport.create("Hexe", team.getColor()));
        this.show(gui, player, team, this.selected.getOrDefault(player.getUniqueId(), Upgrade.Category.GENERAL));
        gui.open(player);
    }

    public void remove(Player player) {
        this.guis.remove(player.getUniqueId());
        this.selected.remove(player.getUniqueId());
    }

    private void show(Gui gui, Player player, KtTeam team, Upgrade.Category category) {
        this.selected.put(player.getUniqueId(), category);
        Upgrade.Category[] categories = Upgrade.Category.values();
        for (int i = 0; i < categories.length; i++) {
            Upgrade.Category entry = categories[i];
            gui.updateItem(i, ShopSupport.category(entry.getDisplayName(), entry.getIcon(), entry == category,
                    event -> this.show(gui, player, team, entry)));
        }
        KtPlayer ktPlayer = this.match.getGame().get(player);
        boolean descriptions = ktPlayer == null || ktPlayer.hasDescriptions();
        int slot = ShopSupport.OFFERS_START;
        for (Upgrade upgrade : Upgrade.values()) {
            if (upgrade.getCategory() == category) {
                gui.updateItem(slot++, new GuiItem(this.display(team, upgrade, descriptions), event -> this.buy(gui, player, team, upgrade)));
            }
        }
        while (slot < ShopSupport.ROWS * 9) {
            gui.removeItem(slot++);
        }
    }

    private ItemStack display(KtTeam team, Upgrade upgrade, boolean descriptions) {
        int level = team.getLevel(upgrade);
        int maxLevel = this.config.getUpgrade(upgrade).maxLevel();
        int price = ShopSupport.upgradePrice(this.config, team, upgrade);
        boolean complete = price < 0;

        ItemBuilder builder = new ItemBuilder(upgrade.getIcon())
                .setName(Messages.itemName(upgrade.getDisplayName(complete ? level : level + 1),
                        complete ? NamedTextColor.GREEN : NamedTextColor.YELLOW))
                .addGlow(level > 0)
                .addFlags(ItemFlag.HIDE_ATTRIBUTES);
        if (descriptions) {
            builder.addLoreLine(Messages.item(upgrade.getDescription(), NamedTextColor.GRAY));
        }
        builder.addLoreLine(Component.empty())
                .addLoreLine(Messages.join(NamedTextColor.GRAY, "Stufe", Prefix.SEPARATOR, Messages.hl(level + "/" + maxLevel)));
        builder.addLoreLine(complete ? Messages.item("Vollständig ausgebaut", NamedTextColor.GREEN) : ShopSupport.priceLine(price));
        return builder.toItemStack();
    }

    private void buy(Gui gui, Player player, KtTeam team, Upgrade upgrade) {
        int price = ShopSupport.upgradePrice(this.config, team, upgrade);
        if (price < 0) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Dieses Upgrade ist bereits vollständig ausgebaut"));
            return;
        }
        if (!Payment.payOrTell(player, team, price)) {
            return;
        }
        int level = team.getLevel(upgrade) + 1;
        team.setLevel(upgrade, level);
        for (Player member : team.getMembers()) {
            this.match.getUpgradeEffects().applyItems(member, team);
        }
        team.audience().sendMessage(Messages.info(Keksturm.PREFIX, player.displayName(), " hat ",
                Messages.hl(upgrade.getDisplayName(level)), " gekauft"));
        team.audience().playSound(net.kyori.adventure.sound.Sound.sound(Sound.BLOCK_ENCHANTMENT_TABLE_USE,
                net.kyori.adventure.sound.Sound.Source.MASTER, 0.8f, 1.2f), net.kyori.adventure.sound.Sound.Emitter.self());
        this.match.getProgress().add(player, ProgressType.UPGRADE_BOUGHT, 1);
        this.show(gui, player, team, upgrade.getCategory());
    }
}
