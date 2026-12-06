package de.fel1x.teamcrimx.forceitembattle.listener;

import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerBucketEntityEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Triggers the item check whenever a player may have received an item, and uses jokers.
 */
public class GameListener implements Listener {

    private final ForceItemBattle plugin;

    public GameListener(ForceItemBattle plugin) {
        this.plugin = plugin;
    }

    private boolean isIngame() {
        return this.plugin.getGamestate() == Gamestate.INGAME;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(EntityPickupItemEvent event) {
        if (this.isIngame() && event.getEntity() instanceof Player player) {
            this.plugin.getItemTracker().schedule(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(InventoryClickEvent event) {
        if (this.isIngame() && event.getWhoClicked() instanceof Player player) {
            this.plugin.getItemTracker().schedule(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(CraftItemEvent event) {
        if (this.isIngame() && event.getWhoClicked() instanceof Player player) {
            this.plugin.getItemTracker().schedule(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(PlayerBucketFillEvent event) {
        if (this.isIngame()) {
            this.plugin.getItemTracker().schedule(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(PlayerBucketEntityEvent event) {
        if (this.isIngame()) {
            this.plugin.getItemTracker().schedule(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void on(FurnaceExtractEvent event) {
        if (this.isIngame()) {
            this.plugin.getItemTracker().schedule(event.getPlayer());
        }
    }

    // no ignoreCancelled: right clicks into the air are fired as cancelled
    @EventHandler
    public void on(PlayerInteractEvent event) {
        if (!this.isIngame() || !event.getAction().isRightClick()) {
            return;
        }
        // the event fires once per hand - without this check a single click could burn two jokers
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType() != Material.BARRIER || event.getAction() == Action.PHYSICAL) {
            return;
        }
        // the barrier is never placed, no matter whether the joker can be used
        event.setCancelled(true);
        this.plugin.getItemTracker().useJoker(player, hand);
    }
}
