package de.fel1x.teamcrimx.crimxpaper.util;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import org.bukkit.Bukkit;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Bridges the blocking API services and the server main thread:
 * <pre>{@code
 * Tasks.async(() -> api.coins().get(uuid), coins -> player.sendMessage(...));
 * }</pre>
 * The supplier runs off the main thread, the consumer on the main thread.
 */
public final class Tasks {

    private Tasks() {
    }

    public static void async(Runnable task) {
        CrimxAPI.get().async(task);
    }

    public static <T> void async(Supplier<T> task, Consumer<T> mainThreadCallback) {
        CrimxAPI.get().async(task).thenAccept(result -> sync(() -> mainThreadCallback.accept(result)));
    }

    public static void sync(Runnable task) {
        if (Bukkit.isPrimaryThread()) {
            task.run();
        } else if (CrimxPaper.getInstance().isEnabled()) {
            Bukkit.getScheduler().runTask(CrimxPaper.getInstance(), task);
        }
    }

    public static void later(long ticks, Runnable task) {
        Bukkit.getScheduler().runTaskLater(CrimxPaper.getInstance(), task, ticks);
    }
}
