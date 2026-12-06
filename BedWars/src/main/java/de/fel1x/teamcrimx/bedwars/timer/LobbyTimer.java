package de.fel1x.teamcrimx.bedwars.timer;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTimer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Countdown until the round starts. Shortened to {@link #FULL_COUNTDOWN} once the round is full;
 * teams are locked in the last seconds.
 */
public class LobbyTimer extends MatchTimer<BedWarsMatch, Gamestate> {

    public static final int FULL_COUNTDOWN = 10;
    public static final int LOCK_SECONDS = 5;

    private final int total;
    private int countdown;

    public LobbyTimer(BedWarsMatch match, int countdown) {
        super(match, Gamestate.LOBBY);
        this.total = countdown;
        this.countdown = countdown;
    }

    public int getCountdown() {
        return this.countdown;
    }

    public void shorten(int seconds) {
        this.countdown = Math.min(this.countdown, seconds);
    }

    @Override
    protected void tick() {
        // the vote ends when a forcemap would be too late, also if the countdown was shortened
        if (this.countdown <= FULL_COUNTDOWN) {
            this.match.finishMapVote();
        }
        if (this.countdown <= 0) {
            // a forced map is still loading - the round starts as soon as it is there
            if (this.match.isMapLoading()) {
                return;
            }
            this.match.startRound();
            return;
        }
        if (this.countdown % 10 == 0 || this.countdown <= 5) {
            this.match.broadcast(Messages.info(BedWars.PREFIX, "Die Runde startet in ", seconds(this.countdown)));
            this.playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1.5f);
        }

        float progress = Math.min(1f, (float) this.countdown / this.total);
        for (Player player : this.match.members()) {
            player.setLevel(this.countdown);
            player.setExp(progress);
        }
        this.countdown--;
    }

    @Override
    protected void onStop() {
        for (Player player : this.match.members()) {
            player.setLevel(0);
            player.setExp(0);
        }
    }
}
