package de.fel1x.teamcrimx.bingo.timer;

import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTimer;
import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import org.bukkit.Sound;

/**
 * Countdown until the round starts. In the last ten seconds the difficulty is fixed and the card
 * is created; teams and settings are locked.
 */
public class LobbyTimer extends MatchTimer<BingoMatch, Gamestate> {

    public static final int DEFAULT_COUNTDOWN = 60;
    public static final int LOCK_SECONDS = 10;

    private int countdown;

    public LobbyTimer(BingoMatch match, int countdown) {
        super(match, Gamestate.LOBBY);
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
        switch (this.countdown) {
            case 60, 50, 40, 30, 20, 10, 5, 4, 3, 2, 1 -> {
                this.match.broadcast(Messages.info(Prefix.BINGO, "Die Runde startet in ", seconds(this.countdown)));
                playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1.5f);
            }
            case 0 -> {
                this.match.startRound();
                return;
            }
            default -> {
            }
        }

        if (this.countdown == LOCK_SECONDS) {
            this.match.createCard();
        }

        float progress = Math.min(1f, (float) this.countdown / DEFAULT_COUNTDOWN);
        this.match.members().forEach(player -> {
            player.setLevel(this.countdown);
            player.setExp(progress);
        });
        this.countdown--;
    }

    @Override
    protected void onStop() {
        this.match.members().forEach(player -> {
            player.setLevel(0);
            player.setExp(0);
        });
    }
}
