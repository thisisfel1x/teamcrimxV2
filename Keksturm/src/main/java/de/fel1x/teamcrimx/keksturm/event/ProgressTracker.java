package de.fel1x.teamcrimx.keksturm.event;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * The progress of a round: counts what players do and pays the reward once a target is reached.
 * Player rewards go into the inventory, team rewards onto the team account.
 */
public final class ProgressTracker {

    private final KtMatch match;
    private final List<KtConfig.ProgressSettings> progress;

    public ProgressTracker(KtMatch match) {
        this.match = match;
        this.progress = match.getKtConfig().getProgress();
    }

    public void add(Player player, ProgressType type, int amount) {
        KtPlayer ktPlayer = this.match.getGame().get(player);
        KtTeam team = this.match.getGame().getTeam(player);
        if (ktPlayer == null || team == null || amount <= 0) {
            return;
        }
        int counter = ktPlayer.addProgress(type, amount);
        for (KtConfig.ProgressSettings settings : this.progress) {
            if (settings.type() != type || counter < settings.target() || !ktPlayer.complete(settings.id())) {
                continue;
            }
            if (settings.team()) {
                team.deposit(settings.reward());
            } else {
                CookieItems.giveCookies(player, settings.reward());
            }
            player.sendMessage(Messages.success(Keksturm.PREFIX, "Fortschritt ", Messages.hl(settings.name()), " abgeschlossen ",
                    Messages.text("(+" + settings.reward() + " Cookies" + (settings.team() ? " aufs Teamkonto)" : ")"), NamedTextColor.GREEN)));
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.2f);
        }
    }

    /**
     * Shows all progress of the round with the state of the player.
     */
    public void open(Player player) {
        KtPlayer ktPlayer = this.match.getGame().get(player);
        if (ktPlayer == null) {
            return;
        }
        int rows = Math.min(6, Math.max(1, (this.progress.size() + 8) / 9));
        Gui gui = Gui.gui().title(Component.text("● Fortschritte")).rows(rows).disableAllInteractions().create();
        for (KtConfig.ProgressSettings settings : this.progress) {
            boolean done = ktPlayer.isCompleted(settings.id());
            int counter = Math.min(settings.target(), ktPlayer.getProgress(settings.type()));
            gui.addItem(new GuiItem(new ItemBuilder(done ? Material.LIME_DYE : Material.GRAY_DYE)
                    .setName(Messages.itemName(settings.name(), done ? NamedTextColor.GREEN : NamedTextColor.YELLOW))
                    .setLore(Messages.item(settings.description(), NamedTextColor.GRAY),
                            Component.empty(),
                            Messages.join(NamedTextColor.GRAY, "Stand", Prefix.SEPARATOR, Messages.hl(counter + "/" + settings.target())),
                            Messages.join(NamedTextColor.GRAY, "Belohnung", Prefix.SEPARATOR,
                                    Messages.hl(settings.reward() + " Cookies" + (settings.team() ? " (Teamkonto)" : ""))))
                    .toItemStack()));
        }
        gui.open(player);
    }
}
