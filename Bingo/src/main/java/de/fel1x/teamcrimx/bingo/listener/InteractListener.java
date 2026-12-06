package de.fel1x.teamcrimx.bingo.listener;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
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
        BingoMatch match = this.bingo.getMatch(player);
        if (match == null || !match.getGamestate().isLobbyPhase()) {
            if (match == null || match.getGamestate() == Gamestate.PREGAME) {
                event.setCancelled(true);
            }
            return;
        }
        event.setCancelled(true);
        if (!event.getAction().isRightClick() || event.getHand() != EquipmentSlot.HAND || !event.hasItem()) {
            return;
        }
        switch (player.getInventory().getHeldItemSlot()) {
            case BingoMatch.SLOT_TEAMS -> match.getInventories().openTeamSelector(player);
            case BingoMatch.SLOT_VOTING -> {
                if (match.isLocked()) {
                    player.sendMessage(Messages.error(Prefix.BINGO, "Du kannst nicht mehr abstimmen"));
                } else {
                    match.getInventories().openVoting(player);
                }
            }
            case BingoMatch.SLOT_SETTINGS -> {
                if (player.hasPermission("bingo.settings")) {
                    match.getInventories().openSettings(player);
                }
            }
            default -> {
            }
        }
    }
}
