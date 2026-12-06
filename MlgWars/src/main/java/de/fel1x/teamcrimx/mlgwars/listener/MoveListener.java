package de.fel1x.teamcrimx.mlgwars.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.Cuboid;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Freezes players during the start countdown and keeps everybody inside the map.
 * The move event fires constantly, so everything but the cheapest checks only runs when a
 * player entered another block.
 */
public class MoveListener implements Listener {

    private static final double BORDER_DAMAGE = 5;
    private static final long BORDER_COOLDOWN_MILLIS = 1_500;

    private final MlgWars mlgWars;
    private final Map<UUID, Long> lastBorderHit = new HashMap<>();

    public MoveListener(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    @EventHandler(ignoreCancelled = true)
    public void on(PlayerMoveEvent event) {
        MlgWarsMatch match = this.mlgWars.getMatch(event.getPlayer());
        if (match == null) {
            return;
        }
        Gamestate gamestate = match.getGamestateHandler().getGamestate();
        if (gamestate == Gamestate.DELAY) {
            // looking around is fine, walking is not
            if (event.hasChangedPosition() && match.getData().getPlayers().contains(event.getPlayer())) {
                Location to = event.getFrom().clone();
                to.setYaw(event.getTo().getYaw());
                to.setPitch(event.getTo().getPitch());
                event.setTo(to);
            }
            return;
        }
        if ((gamestate != Gamestate.PREGAME && gamestate != Gamestate.INGAME) || !event.hasChangedBlock()) {
            return;
        }

        Cuboid map = match.getData().getMapRegion();
        Location to = event.getTo();
        if (map == null || !to.getWorld().equals(map.getWorld()) || map.contains(to.getBlockX(), to.getBlockZ())) {
            return;
        }
        Player player = event.getPlayer();
        Location middle = match.getSpectatorSpawn();
        if (!match.getData().getPlayers().contains(player)) {
            player.teleport(middle);
            return;
        }

        long now = System.currentTimeMillis();
        Long last = this.lastBorderHit.get(player.getUniqueId());
        if (last != null && now - last < BORDER_COOLDOWN_MILLIS) {
            return;
        }
        this.lastBorderHit.put(player.getUniqueId(), now);

        // push the player back towards the middle of the map
        Vector direction = middle.toVector().subtract(to.toVector()).setY(0);
        if (direction.lengthSquared() > 0) {
            player.setVelocity(direction.normalize().multiply(1.5).setY(1.2));
        }
        player.sendMessage(Messages.error(Prefix.MLGWARS, "Du darfst die Map nicht verlassen!"));
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_BREAK, 1f, 1.5f);
        player.damage(BORDER_DAMAGE);
    }

    @EventHandler
    public void on(PlayerQuitEvent event) {
        this.lastBorderHit.remove(event.getPlayer().getUniqueId());
    }
}
