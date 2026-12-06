package de.fel1x.teamcrimx.bedwars.timer;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTimer;

/**
 * Waiting for enough players.
 */
public class IdleTimer extends MatchTimer<BedWarsMatch, Gamestate> {

    private int seconds;

    public IdleTimer(BedWarsMatch match) {
        super(match, Gamestate.IDLE);
    }

    @Override
    protected void tick() {
        if (this.seconds++ % 30 != 0) {
            return;
        }
        int needed = this.match.getMinPlayers() - this.match.getGame().getLobbyPlayers().size();
        if (needed > 0 && !this.match.players().isEmpty()) {
            this.match.broadcast(Messages.info(BedWars.PREFIX, "Warten auf ", Messages.hl(needed == 1 ? "einen" : String.valueOf(needed)),
                    needed == 1 ? " weiteren Spieler" : " weitere Spieler"));
        }
    }
}
