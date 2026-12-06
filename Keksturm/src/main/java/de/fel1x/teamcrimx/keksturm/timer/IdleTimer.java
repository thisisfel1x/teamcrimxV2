package de.fel1x.teamcrimx.keksturm.timer;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTimer;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;

/**
 * Waiting for enough players.
 */
public class IdleTimer extends MatchTimer<KtMatch, Gamestate> {

    private int seconds;

    public IdleTimer(KtMatch match) {
        super(match, Gamestate.IDLE);
    }

    @Override
    protected void tick() {
        this.match.getLobbyTips().tick(this.match.getGame());
        if (this.seconds++ % 30 != 0) {
            return;
        }
        int needed = this.match.getMinPlayers() - this.match.getGame().getLobbyCount();
        if (needed > 0 && !this.match.players().isEmpty()) {
            this.match.broadcast(Messages.info(Keksturm.PREFIX, "Warten auf ", Messages.hl(needed == 1 ? "einen" : String.valueOf(needed)),
                    needed == 1 ? " weiteren Spieler" : " weitere Spieler"));
        }
    }
}
