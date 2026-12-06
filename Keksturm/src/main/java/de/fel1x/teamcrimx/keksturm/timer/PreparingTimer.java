package de.fel1x.teamcrimx.keksturm.timer;

import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTimer;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;

/**
 * The map and the waiting lobby of the match are being loaded.
 */
public class PreparingTimer extends MatchTimer<KtMatch, Gamestate> {

    public PreparingTimer(KtMatch match) {
        super(match, Gamestate.PREPARING);
    }
}
