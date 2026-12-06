package de.fel1x.teamcrimx.keksturm.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;

/**
 * The map is being loaded from the database.
 */
public class PreparingTimer extends GameTimer<Keksturm, Gamestate> {

    public PreparingTimer(Keksturm plugin) {
        super(plugin, Gamestate.PREPARING);
    }
}
