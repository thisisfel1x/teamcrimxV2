package de.fel1x.teamcrimx.mlgwars.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.timer.LobbyTimer;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

/**
 * Lobby hotbar, spectator compass and the instant soup.
 */
public class InteractListener implements Listener {

    private static final double SOUP_HEAL = 3.5;

    private final MlgWars mlgWars;

    public InteractListener(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void on(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        MlgWarsMatch match = this.mlgWars.getMatch(player);
        GamePlayer gamePlayer = match != null ? match.getData().get(player) : null;
        if (gamePlayer == null) {
            // no match yet (on the way in) - nothing to touch
            event.setCancelled(true);
            return;
        }
        boolean rightClick = event.getAction().isRightClick() && event.getHand() == EquipmentSlot.HAND;
        switch (match.getGamestateHandler().getGamestate()) {
            case PREPARING, DELAY, ENDING -> event.setCancelled(true);
            case IDLE, LOBBY -> {
                event.setCancelled(true);
                if (rightClick && event.hasItem()) {
                    this.handleLobbyItem(match, player);
                }
            }
            case PREGAME, INGAME -> {
                if (!gamePlayer.isPlayer()) {
                    event.setCancelled(true);
                    if (rightClick && event.getMaterial() == Material.COMPASS) {
                        match.getSpectatorInventory().open(player);
                    }
                } else if (rightClick && event.getMaterial() == Material.MUSHROOM_STEW) {
                    this.eatSoup(event, player);
                }
            }
        }
    }

    private void handleLobbyItem(MlgWarsMatch match, Player player) {
        boolean locked = match.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS;
        switch (player.getInventory().getHeldItemSlot()) {
            case GamePlayer.SLOT_KIT_SELECTION -> {
                player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 1f, 0.75f);
                this.mlgWars.getKitInventory().open(player);
            }
            case GamePlayer.SLOT_TEAM_SELECTION -> {
                if (match.getTeamInventory() != null) {
                    player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_PLACE, 1f, 1.2f);
                    match.getTeamInventory().open(player);
                }
            }
            case GamePlayer.SLOT_FORCEMAP -> {
                if (!player.hasPermission("mlgwars.forcemap")) {
                    return;
                }
                if (locked) {
                    player.sendMessage(Messages.error(Prefix.MLGWARS, "Du kannst die Map nicht mehr ändern"));
                } else if (match.getForcemapInventory() != null) {
                    match.getForcemapInventory().open(player);
                }
            }
            case GamePlayer.SLOT_MAP_VOTE -> {
                if (match.getMapVote() != null) {
                    match.getMapVote().open(player);
                }
            }
            case GamePlayer.SLOT_MODE_VOTE -> {
                if (match.getTeamSize() != 1) {
                    return;
                }
                if (locked) {
                    player.sendMessage(Messages.error(Prefix.MLGWARS, "Du kannst nicht mehr abstimmen"));
                } else {
                    match.getGameTypeVoteInventory().open(player);
                }
            }
            default -> {
            }
        }
    }

    private void eatSoup(PlayerInteractEvent event, Player player) {
        double maxHealth = player.getAttribute(Attribute.MAX_HEALTH).getValue();
        if (player.getHealth() >= maxHealth - 1) {
            return;
        }
        event.setCancelled(true);
        player.setHealth(Math.min(maxHealth, player.getHealth() + SOUP_HEAL));
        player.getInventory().setItemInMainHand(new org.bukkit.inventory.ItemStack(Material.BOWL));
    }
}
