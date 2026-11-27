package de.fel1x.teamcrimx.bedwars.listener;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.bedwars.inventory.ForcemapInventory;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.network.NetworkBridge;
import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;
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

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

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
        Gamestate gamestate = this.bedWars.getGamestate();

        if (gamestate.isLobbyPhase() || gamestate == Gamestate.ENDING) {
            event.setCancelled(true);
            if (event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick()) {
                return;
            }
            ItemStack item = event.getItem();
            if (ConnectionListener.TEAMS.isSimilar(item)) {
                this.bedWars.getTeamSelector().open(player);
            } else if (ConnectionListener.FORCEMAP.isSimilar(item) && player.hasPermission(ForcemapInventory.PERMISSION)) {
                this.bedWars.getForcemapInventory().open(player);
            } else if (ConnectionListener.LEAVE.isSimilar(item)) {
                this.sendToLobby(player.getUniqueId());
            }
            return;
        }

        if (!this.bedWars.getGame().isAlive(player)) {
            event.setCancelled(true);
            return;
        }

        // every ender chest is the chest of the own team
        Block block = event.getClickedBlock();
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && block != null && block.getType() == Material.ENDER_CHEST
                && !player.isSneaking()) {
            event.setCancelled(true);
            BedWarsPlayer bedWarsPlayer = this.bedWars.getGame().get(player);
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
        BedWarsPlayer bedWarsPlayer = this.bedWars.getGame().get(player);
        if (this.bedWars.getGamestate() == Gamestate.INGAME && bedWarsPlayer != null && bedWarsPlayer.getTeam() != null
                && bedWarsPlayer.isAlive() && event.getHand() == EquipmentSlot.HAND) {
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

    private void sendToLobby(UUID uniqueId) {
        String lobbyTask = this.bedWars.getConfig().getString("lobby-task", "Lobby");
        CrimxAPI.get().async(() -> {
            NetworkBridge network = CrimxAPI.get().network();
            List<ServerInfo> lobbies = network.getServers().stream()
                    .filter(server -> server.task().equalsIgnoreCase(lobbyTask) && server.online() && server.freeSlots() > 0)
                    .toList();
            if (lobbies.isEmpty()) {
                network.connectToFallback(uniqueId);
            } else {
                network.connect(uniqueId, lobbies.get(ThreadLocalRandom.current().nextInt(lobbies.size())).name());
            }
        });
    }
}
