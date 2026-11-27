package de.fel1x.teamcrimx.bingo.listener;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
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

    private final Bingo bingo;

    public InteractListener(Bingo bingo) {
        this.bingo = bingo;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void on(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (this.bingo.isInSetup() || !this.bingo.getGamestate().isLobbyPhase()) {
            if (this.bingo.getGamestate() == de.fel1x.teamcrimx.bingo.game.Gamestate.PREGAME) {
                event.setCancelled(true);
            }
            return;
        }

        event.setCancelled(true);
        if (!event.getAction().isRightClick() || event.getHand() != EquipmentSlot.HAND || !event.hasItem()) {
            return;
        }

        switch (player.getInventory().getHeldItemSlot()) {
            case ConnectionListener.SLOT_TEAMS -> this.bingo.getInventories().openTeamSelector(player);
            case ConnectionListener.SLOT_VOTING -> {
                if (this.bingo.isLocked()) {
                    player.sendMessage(Messages.error(Prefix.BINGO, "Du kannst nicht mehr abstimmen"));
                } else {
                    this.bingo.getInventories().openVoting(player);
                }
            }
            case ConnectionListener.SLOT_SETTINGS -> {
                if (player.hasPermission("bingo.settings")) {
                    this.bingo.getInventories().openSettings(player);
                }
            }
            default -> {
            }
        }
    }
}
