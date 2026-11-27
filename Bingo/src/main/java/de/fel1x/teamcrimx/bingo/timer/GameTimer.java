package de.fel1x.teamcrimx.bingo.timer;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

/**
 * One phase of the game. Exactly one timer is active at a time ({@link Bingo#startTimer});
 * starting a timer switches the game state and runs {@link #tick()} once per second.
 */
public abstract class GameTimer {

    protected final Bingo bingo;
    private final Gamestate gamestate;
    private BukkitTask task;

    protected GameTimer(Bingo bingo, Gamestate gamestate) {
        this.bingo = bingo;
        this.gamestate = gamestate;
    }

    public Gamestate getGamestate() {
        return this.gamestate;
    }

    public final void start() {
        this.onStart();
        if (this.bingo.getTimer() == this) {
            this.task = Bukkit.getScheduler().runTaskTimer(this.bingo, this::tick, 0L, 20L);
        }
    }

    public final void stop() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
        this.onStop();
    }

    protected void onStart() {
    }

    protected void onStop() {
    }

    protected abstract void tick();

    protected static void playSound(org.bukkit.Sound sound, float pitch) {
        Bukkit.getServer().playSound(Sound.sound(sound, Sound.Source.MASTER, 1f, pitch));
    }

    /** {@code einer Sekunde} / {@code 5 Sekunden}, highlighted */
    protected static Component seconds(int seconds) {
        return Messages.hl(seconds == 1 ? "einer Sekunde" : seconds + " Sekunden");
    }
}
