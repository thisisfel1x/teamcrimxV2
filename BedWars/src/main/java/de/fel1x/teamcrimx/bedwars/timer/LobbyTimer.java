package de.fel1x.teamcrimx.bedwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import org.bukkit.Bukkit;
import org.bukkit.Sound;

/**
 * Countdown until the round starts. Shortened to {@link #FULL_COUNTDOWN} once the server is full;
 * teams are locked in the last seconds.
 */
public class LobbyTimer extends GameTimer<BedWars, Gamestate> {

    public static final int FULL_COUNTDOWN = 10;
    public static final int LOCK_SECONDS = 5;

    private final int total;
    private int countdown;

    public LobbyTimer(BedWars bedWars, int countdown) {
        super(bedWars, Gamestate.LOBBY);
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
            this.plugin.finishMapVote();
        }
        if (this.countdown <= 0) {
            // a forced map is still loading - the round starts as soon as it is there
            if (this.plugin.isMapLoading()) {
                return;
            }
            this.plugin.startRound();
            return;
        }
        if (this.countdown % 10 == 0 || this.countdown <= 5) {
            Bukkit.broadcast(Messages.info(BedWars.PREFIX, "Die Runde startet in ", seconds(this.countdown)));
            playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1.5f);
        }

        float progress = Math.min(1f, (float) this.countdown / this.total);
        Bukkit.getOnlinePlayers().forEach(player -> {
            player.setLevel(this.countdown);
            player.setExp(progress);
        });
        this.countdown--;
    }

    @Override
    protected void onStop() {
        Bukkit.getOnlinePlayers().forEach(player -> {
            player.setLevel(0);
            player.setExp(0);
        });
    }
}
