package de.fel1x.teamcrimx.bedwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;

/**
 * The round is running. Counts the time for the scoreboard; a round ends after
 * {@code max-game-minutes} as a draw.
 */
public class InGameTimer extends GameTimer<BedWars, Gamestate> {

    private int seconds;

    public InGameTimer(BedWars bedWars) {
        super(bedWars, Gamestate.INGAME);
    }

    public int getSeconds() {
        return this.seconds;
    }

    @Override
    protected void tick() {
        this.plugin.getScoreboardHandler().updateTime(this.seconds);
        int maxMinutes = this.plugin.getConfig().getInt("max-game-minutes", 60);
        if (maxMinutes > 0 && this.seconds >= maxMinutes * 60) {
            this.plugin.finish(null);
            return;
        }
        this.seconds++;
    }

    public static String format(int seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }
}
