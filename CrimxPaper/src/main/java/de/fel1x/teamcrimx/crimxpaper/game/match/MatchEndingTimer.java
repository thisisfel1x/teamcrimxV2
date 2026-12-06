package de.fel1x.teamcrimx.crimxpaper.game.match;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;

/**
 * The round is over: after a countdown the match closes and its players go to a lobby. Players
 * get the same messages as on a server that restarts after its round.
 */
public class MatchEndingTimer<M extends GameMatch, S> extends MatchTimer<M, S> {

    private final Component prefix;
    private int countdown;

    public MatchEndingTimer(M match, S gamestate, Component prefix) {
        this(match, gamestate, prefix, 20);
    }

    public MatchEndingTimer(M match, S gamestate, Component prefix, int seconds) {
        super(match, gamestate);
        this.prefix = prefix;
        this.countdown = seconds;
    }

    @Override
    protected void tick() {
        switch (this.countdown) {
            case 20, 10, 5, 4, 3, 2, 1 -> {
                this.match.broadcast(Messages.error(this.prefix, "Der Server startet in ", seconds(this.countdown), " neu"));
                this.playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1.5f);
            }
            case 0 -> {
                this.match.broadcast(Messages.error(this.prefix, "Der Server startet neu"));
                // closing cancels this timer
                this.match.close();
                return;
            }
            default -> {
            }
        }
        this.countdown--;
    }

    public int getCountdown() {
        return this.countdown;
    }
}
