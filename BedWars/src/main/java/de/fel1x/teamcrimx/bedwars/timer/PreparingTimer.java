package de.fel1x.teamcrimx.bedwars.timer;

import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTimer;

/**
 * The map and the waiting lobby of the match are being loaded.
 */
public class PreparingTimer extends MatchTimer<BedWarsMatch, Gamestate> {

    public PreparingTimer(BedWarsMatch match) {
        super(match, Gamestate.PREPARING);
    }
}
