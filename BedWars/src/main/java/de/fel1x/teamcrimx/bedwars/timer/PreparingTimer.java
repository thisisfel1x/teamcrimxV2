package de.fel1x.teamcrimx.bedwars.timer;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;

/**
 * The map is being loaded from the database.
 */
public class PreparingTimer extends GameTimer {

    public PreparingTimer(BedWars bedWars) {
        super(bedWars, Gamestate.PREPARING);
    }
}
