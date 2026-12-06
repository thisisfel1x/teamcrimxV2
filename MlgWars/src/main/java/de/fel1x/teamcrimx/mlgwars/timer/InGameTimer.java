package de.fel1x.teamcrimx.mlgwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTimer;
import de.fel1x.teamcrimx.mlgwars.Data;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * The fight. Runs the game type logic once per second.
 */
public class InGameTimer extends MatchTimer<MlgWarsMatch, Gamestate> {

    public InGameTimer(MlgWarsMatch match) {
        super(match, Gamestate.INGAME, 20L);
    }

    @Override
    protected void tick() {
        this.match.getGameType().gameTick();
        updatePlayers(this.match);
    }

    /**
     * Refreshes the action bar and lets every compass point to the nearest enemy.
     */
    static void updatePlayers(MlgWarsMatch match) {
        Data data = match.getData();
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
