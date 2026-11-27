package de.fel1x.teamcrimx.bingo.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import org.bukkit.Bukkit;

/**
 * Waiting for enough players.
 */
public class IdleTimer extends GameTimer<Bingo, Gamestate> {

    private int seconds;

    public IdleTimer(Bingo bingo) {
        super(bingo, Gamestate.IDLE);
    }

    @Override
    protected void tick() {
        if (this.seconds++ % 30 != 0) {
            return;
        }
        int needed = this.plugin.getMinPlayers() - this.plugin.getGame().getPlayers().size();
        if (needed > 0 && !Bukkit.getOnlinePlayers().isEmpty()) {
            Bukkit.broadcast(Messages.info(Prefix.BINGO, "Warten auf ", Messages.hl(needed == 1 ? "einen" : String.valueOf(needed)),
                    needed == 1 ? " weiteren Spieler" : " weitere Spieler"));
        }
    }
}
