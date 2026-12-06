package de.fel1x.teamcrimx.keksturm.listener;

import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.event.ProgressType;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Counts what the progress and the stats need: picked up cookies, cookies from the rain and walked
 * blocks.
 */
public class ProgressListener implements Listener {

    private final Keksturm plugin;

    public ProgressListener(Keksturm plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        KtMatch match = this.plugin.getMatch(player);
        if (match == null || match.getGamestate() != Gamestate.INGAME) {
            return;
        }
        ItemStack item = event.getItem().getItemStack();
        if (!CookieItems.isCookie(item)) {
            return;
        }
        KtGame game = match.getGame();
        KtPlayer ktPlayer = game.get(player);
        if (ktPlayer == null || !game.isPlaying(player)) {
            return;
        }
        int amount = item.getAmount();
        ktPlayer.addCollectedCookies(amount);
        if (match.getCookieRain().takeRainItem(event.getItem().getUniqueId())) {
            match.getProgress().add(player, ProgressType.RAIN_COOKIES, amount);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        Player player = event.getPlayer();
        KtMatch match = this.plugin.getMatch(player);
        if (match == null || match.getGamestate() != Gamestate.INGAME) {
            return;
        }
        // only horizontal movement counts, not falling or towering up
        if (event.getFrom().getBlockX() == event.getTo().getBlockX() && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }
        if (match.getGame().isPlaying(player)) {
            match.getProgress().add(player, ProgressType.WALK, 1);
        }
    }
}
