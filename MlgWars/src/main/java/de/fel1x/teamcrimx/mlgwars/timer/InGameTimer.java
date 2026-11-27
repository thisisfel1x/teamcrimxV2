package de.fel1x.teamcrimx.mlgwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.mlgwars.Data;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * The fight. Runs the game type logic once per second.
 */
public class InGameTimer extends GameTimer<MlgWars, Gamestate> {

    public InGameTimer(MlgWars mlgWars) {
        super(mlgWars, Gamestate.INGAME, 20L);
    }

    @Override
    protected void tick() {
        this.plugin.getGameType().gameTick();
        updatePlayers(this.plugin);
    }

    /**
     * Refreshes the action bar and lets every compass point to the nearest enemy.
     */
    static void updatePlayers(MlgWars mlgWars) {
        Data data = mlgWars.getData();
        for (Player player : data.getPlayers()) {
            GamePlayer gamePlayer = data.getGamePlayers().get(player.getUniqueId());
            if (!gamePlayer.isActionbarOverridden()) {
                gamePlayer.getMlgActionbar().sendActionbar(player, null);
            }

            Location location = player.getLocation();
            Player nearest = null;
            double nearestDistance = Double.MAX_VALUE;
            for (Player other : data.getPlayers()) {
                GamePlayer otherGamePlayer = data.getGamePlayers().get(other.getUniqueId());
                if (other == player || !other.getWorld().equals(player.getWorld())
                        || otherGamePlayer.getPlayerMlgWarsTeamId() == gamePlayer.getPlayerMlgWarsTeamId()) {
                    continue;
                }
                double distance = other.getLocation().distanceSquared(location);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = other;
                }
            }
            if (nearest != null) {
                player.setCompassTarget(nearest.getLocation());
            }
        }
    }
}
