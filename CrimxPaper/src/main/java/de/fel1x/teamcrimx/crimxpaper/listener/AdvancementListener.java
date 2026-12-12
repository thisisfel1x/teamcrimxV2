package de.fel1x.teamcrimx.crimxpaper.listener;

import com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRecipeDiscoverEvent;

/**
 * No advancements and no recipe unlocks on the network: picking up or clicking items would
 * otherwise show "Advancement made" and "New recipes unlocked" toasts during a round. Crafting
 * itself still works, only the recipe book stays empty. Switched by {@code disable-advancements}.
 */
public final class AdvancementListener implements Listener {

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void on(PlayerAdvancementCriterionGrantEvent event) {
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void on(PlayerRecipeDiscoverEvent event) {
        event.setCancelled(true);
    }
}
