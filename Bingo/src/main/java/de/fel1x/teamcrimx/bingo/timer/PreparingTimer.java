package de.fel1x.teamcrimx.bingo.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.game.Gamestate;

/**
 * The world is being generated. Nobody can join; the cloud sees the server as "in game".
 */
public class PreparingTimer extends GameTimer<Bingo, Gamestate> {

    public PreparingTimer(Bingo bingo) {
        super(bingo, Gamestate.PREPARING);
    }

    @Override
    protected void tick() {
    }
}
