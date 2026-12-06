package de.fel1x.teamcrimx.bedwars.listener;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.bedwars.inventory.ForcemapInventory;
import de.fel1x.teamcrimx.crimxpaper.game.LobbyTransfer;
import de.fel1x.teamcrimx.crimxpaper.game.vote.MapVote;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Lobby items, the shop villagers and the team chest.
 */
public class InteractListener implements Listener {

    private final BedWars bedWars;

    public InteractListener(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        BedWarsMatch match = this.bedWars.getMatch(player);
        if (match == null || match.getGameOrNull() == null) {
            event.setCancelled(true);
            return;
        }
        Gamestate gamestate = match.getGamestate();
        if (gamestate.isLobbyPhase() || gamestate == Gamestate.ENDING) {
            event.setCancelled(true);
            if (event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick()) {
                return;
            }
            ItemStack item = event.getItem();
            if (LobbyItems.TEAMS.isSimilar(item)) {
                match.getTeamSelector().open(player);
            } else if (LobbyItems.FORCEMAP.isSimilar(item) && player.hasPermission(ForcemapInventory.PERMISSION)) {
                match.getForcemapInventory().open(player);
            } else if (MapVote.HOTBAR_ITEM.isSimilar(item) && match.getMapVote() != null) {
                match.getMapVote().open(player);
            } else if (LobbyItems.LEAVE.isSimilar(item)) {
                LobbyTransfer.send(player.getUniqueId(), this.bedWars.getConfig().getString("lobby-task", "Lobby"));
            }
            return;
        }
        if (!match.getGame().isAlive(player)) {
            event.setCancelled(true);
            return;
        }

        // every ender chest is the chest of the own team
        Block block = event.getClickedBlock();
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && block != null && block.getType() == Material.ENDER_CHEST
                && !player.isSneaking()) {
            event.setCancelled(true);
            BedWarsPlayer bedWarsPlayer = match.getGame().get(player);
            if (bedWarsPlayer != null && bedWarsPlayer.getTeam() != null) {
                player.openInventory(bedWarsPlayer.getTeam().getTeamChest());
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(PlayerInteractEntityEvent event) {
        if (!this.bedWars.isShop(event.getRightClicked())) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        BedWarsMatch match = this.bedWars.getMatch(player);
        if (match == null || match.getGamestate() != Gamestate.INGAME || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        BedWarsPlayer bedWarsPlayer = match.getGame().get(player);
        if (bedWarsPlayer != null && bedWarsPlayer.getTeam() != null && bedWarsPlayer.isAlive()) {
            this.bedWars.getShopGui().open(player, bedWarsPlayer.getTeam());
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(PlayerInteractAtEntityEvent event) {
        if (this.bedWars.isShop(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void on(PlayerArmorStandManipulateEvent event) {
        event.setCancelled(true);
    }
}
