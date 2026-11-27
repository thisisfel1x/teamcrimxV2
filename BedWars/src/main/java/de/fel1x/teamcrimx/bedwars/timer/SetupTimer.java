package de.fel1x.teamcrimx.bedwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;

/**
 * Setup server: no rounds, only map setup.
 */
public class SetupTimer extends GameTimer<BedWars, Gamestate> {

    public SetupTimer(BedWars bedWars) {
        super(bedWars, Gamestate.SETUP);
    }
}
