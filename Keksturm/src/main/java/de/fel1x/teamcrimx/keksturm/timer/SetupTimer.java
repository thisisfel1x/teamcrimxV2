package de.fel1x.teamcrimx.keksturm.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;

/**
 * Setup server: no rounds, only map setup.
 */
public class SetupTimer extends GameTimer<Keksturm, Gamestate> {

    public SetupTimer(Keksturm plugin) {
        super(plugin, Gamestate.SETUP);
    }
}
