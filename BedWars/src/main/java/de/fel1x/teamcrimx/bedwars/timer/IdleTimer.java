package de.fel1x.teamcrimx.bedwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import org.bukkit.Bukkit;

/**
 * Waiting for enough players.
 */
public class IdleTimer extends GameTimer<BedWars, Gamestate> {

    private int seconds;

    public IdleTimer(BedWars bedWars) {
        super(bedWars, Gamestate.IDLE);
    }

    @Override
    protected void tick() {
        if (this.seconds++ % 30 != 0) {
            return;
        }
        int needed = this.plugin.getMinPlayers() - this.plugin.getGame().getLobbyPlayers().size();
        if (needed > 0 && !Bukkit.getOnlinePlayers().isEmpty()) {
            Bukkit.broadcast(Messages.info(BedWars.PREFIX, "Warten auf ", Messages.hl(needed == 1 ? "einen" : String.valueOf(needed)),
                    needed == 1 ? " weiteren Spieler" : " weitere Spieler"));
        }
    }
}
