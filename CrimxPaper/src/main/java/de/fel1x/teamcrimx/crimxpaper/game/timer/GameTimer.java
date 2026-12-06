package de.fel1x.teamcrimx.crimxpaper.game.timer;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * One phase of a game (waiting, countdown, round, ending, ...). Exactly one timer is active at a
 * time, managed by {@link GameTimers}; the active timer runs {@link #tick()} once per period.
 *
 * @param <P> the game plugin, available as {@link #plugin}
 * @param <S> the game state enum of the game
 */
public abstract class GameTimer<P extends Plugin, S> {

    protected final P plugin;
    private final S gamestate;
    private final long periodTicks;
    private BukkitTask task;

    protected GameTimer(P plugin, S gamestate) {
        this(plugin, gamestate, 20L);
    }

    protected GameTimer(P plugin, S gamestate, long periodTicks) {
        this.plugin = plugin;
        this.gamestate = gamestate;
        this.periodTicks = periodTicks;
    }

    public S getGamestate() {
        return this.gamestate;
    }

    final void start(GameTimers<S> owner) {
        if (this.task != null) {
            return;
        }
        this.onStart();
        // onStart may already have switched to another timer
        if (owner.current() == this) {
            this.task = this.schedule(this::tick, this.periodTicks);
        }
    }

    final void stop() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
        this.onStop();
    }

    /** Starts the repeating task of the timer; match timers use the tasks of their match */
    protected BukkitTask schedule(Runnable tick, long periodTicks) {
        return Bukkit.getScheduler().runTaskTimer(this.plugin, tick, 0L, periodTicks);
    }

    /** @return who hears the sounds of the timer: the whole server, or the match of a match timer */
    protected Audience audience() {
        return Bukkit.getServer();
    }

    protected void onStart() {
    }

    protected void onStop() {
    }

    protected void tick() {
    }

    protected void playSound(org.bukkit.Sound sound, float pitch) {
        this.playSound(sound, 1f, pitch);
    }

    protected void playSound(org.bukkit.Sound sound, float volume, float pitch) {
        this.audience().playSound(Sound.sound(sound, Sound.Source.MASTER, volume, pitch));
    }

    /** {@code einer Sekunde} / {@code 5 Sekunden}, highlighted */
    protected static Component seconds(int seconds) {
        return Messages.hl(seconds == 1 ? "einer Sekunde" : seconds + " Sekunden");
    }
}
