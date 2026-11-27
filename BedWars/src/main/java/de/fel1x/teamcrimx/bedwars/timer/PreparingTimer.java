package de.fel1x.teamcrimx.bedwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;

/**
 * The map is being loaded from the database.
 */
public class PreparingTimer extends GameTimer<BedWars, Gamestate> {

    public PreparingTimer(BedWars bedWars) {
        super(bedWars, Gamestate.PREPARING);
    }
}
