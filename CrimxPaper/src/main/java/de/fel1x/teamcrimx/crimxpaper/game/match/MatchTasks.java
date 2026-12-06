package de.fel1x.teamcrimx.crimxpaper.game.match;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The scheduler of one match: every task is cancelled when the match closes, so nothing of an old
 * match keeps running. Main thread only.
 */
public final class MatchTasks {

    private final Plugin plugin;
    private final Set<BukkitTask> tasks = new HashSet<>();
    private boolean closed;

    MatchTasks(Plugin plugin) {
        this.plugin = plugin;
    }

    public BukkitTask run(Runnable task) {
        return this.later(task, 0L);
    }

    public BukkitTask later(Runnable task, long delayTicks) {
        BukkitTask[] holder = new BukkitTask[1];
        holder[0] = Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            this.tasks.remove(holder[0]);
            task.run();
        }, delayTicks);
        return this.add(holder[0]);
    }

    public BukkitTask timer(Runnable task, long delayTicks, long periodTicks) {
        return this.add(Bukkit.getScheduler().runTaskTimer(this.plugin, task, delayTicks, periodTicks));
    }

    private BukkitTask add(BukkitTask task) {
        if (this.closed) {
            task.cancel();
            return task;
        }
        this.tasks.removeIf(BukkitTask::isCancelled);
        this.tasks.add(task);
        return task;
    }

    void cancelAll() {
        this.closed = true;
        List.copyOf(this.tasks).forEach(BukkitTask::cancel);
        this.tasks.clear();
    }
}
