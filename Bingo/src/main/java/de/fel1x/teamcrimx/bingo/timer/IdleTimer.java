package de.fel1x.teamcrimx.bingo.timer;

import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTimer;
import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;

/**
 * Waiting for enough players.
 */
public class IdleTimer extends MatchTimer<BingoMatch, Gamestate> {

    private int seconds;

    public IdleTimer(BingoMatch match) {
        super(match, Gamestate.IDLE);
    }

    @Override
    protected void tick() {
        if (this.seconds++ % 30 != 0) {
            return;
        }
        int needed = this.match.getMinPlayers() - this.match.getGame().getPlayers().size();
        if (needed > 0 && !this.match.members().isEmpty()) {
            this.match.broadcast(Messages.info(Prefix.BINGO, "Warten auf ", Messages.hl(needed == 1 ? "einen" : String.valueOf(needed)),
                    needed == 1 ? " weiteren Spieler" : " weitere Spieler"));
        }
    }
}
