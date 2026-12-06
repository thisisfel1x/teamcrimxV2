package de.fel1x.teamcrimx.mlgwars.utils;

import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTasks;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

/**
 * A repeating task of a match that can cancel itself like a {@code BukkitRunnable}, but runs on
 * the {@link MatchTasks} of the match - so it stops at the latest when the match closes.
 */
public abstract class MatchRunnable implements Runnable {

    private @Nullable BukkitTask task;

    /** Runs {@link #run()} every {@code periodTicks} after {@code delayTicks} */
    public final MatchRunnable start(MatchTasks tasks, long delayTicks, long periodTicks) {
        this.task = tasks.timer(this, delayTicks, periodTicks);
        return this;
    }

    /** Runs {@link #run()} once after {@code delayTicks} */
    public final MatchRunnable startLater(MatchTasks tasks, long delayTicks) {
        this.task = tasks.later(this, delayTicks);
        return this;
    }

    public final void cancel() {
        if (this.task != null) {
            this.task.cancel();
        }
    }
}
