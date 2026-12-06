package de.fel1x.teamcrimx.forceitembattle.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

/**
 * Hotbar of the waiting lobby.
 */
public class InteractListener implements Listener {

    private final ForceItemBattle plugin;

    public InteractListener(ForceItemBattle plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void on(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (this.plugin.isInSetup() || !this.plugin.getGamestate().isLobbyPhase()) {
            if (this.plugin.getGamestate() == Gamestate.PREGAME || this.plugin.getGamestate().isOver()) {
                event.setCancelled(true);
            }
            return;
        }

        event.setCancelled(true);
        if (!event.getAction().isRightClick() || event.getHand() != EquipmentSlot.HAND || !event.hasItem()) {
            return;
        }

        switch (player.getInventory().getHeldItemSlot()) {
            case ConnectionListener.SLOT_TEAMS -> this.plugin.getInventories().openTeamSelector(player);
            case ConnectionListener.SLOT_VOTING -> {
                if (this.plugin.isLocked()) {
                    player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Du kannst nicht mehr abstimmen"));
                } else {
                    this.plugin.getInventories().openVoting(player);
                }
            }
            case ConnectionListener.SLOT_SETTINGS -> {
                if (player.hasPermission("forceitembattle.settings")) {
                    this.plugin.getInventories().openSettings(player);
                }
            }
            default -> {
            }
        }
    }
}
