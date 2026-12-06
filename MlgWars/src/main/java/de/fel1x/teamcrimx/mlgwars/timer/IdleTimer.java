package de.fel1x.teamcrimx.mlgwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTimer;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;

/**
 * Waiting for enough players.
 */
public class IdleTimer extends MatchTimer<MlgWarsMatch, Gamestate> {

    public IdleTimer(MlgWarsMatch match) {
        super(match, Gamestate.IDLE, 15 * 20L);
    }

    @Override
    protected void tick() {
        int needed = this.match.getMinPlayers() - this.match.getData().getPlayers().size();
        if (needed <= 0) {
            return;
        }
        this.match.broadcast(Messages.info(Prefix.MLGWARS, "Warten auf ",
                Messages.hl(needed == 1 ? "einen" : String.valueOf(needed)),
                needed == 1 ? " weiteren Spieler" : " weitere Spieler"));
    }
}
