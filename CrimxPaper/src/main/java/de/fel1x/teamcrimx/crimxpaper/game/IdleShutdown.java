package de.fel1x.teamcrimx.crimxpaper.game;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.function.BooleanSupplier;

/**
 * Stops a server that has been empty for a while, so servers started on request do not keep
 * running for nobody.
 */
public final class IdleShutdown {

    private static final long CHECK_TICKS = 20L * 30;

    private IdleShutdown() {
    }

    /**
     * @param minutes how long the server may be empty, 0 or less switches the shutdown off
     * @param active  whether an empty server may be stopped right now (e.g. not while a map loads)
     */
    public static void start(Plugin plugin, int minutes, BooleanSupplier active) {
        if (minutes <= 0) {
            return;
        }
        long limit = minutes * 60_000L;
        long[] emptySince = {System.currentTimeMillis()};
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long now = System.currentTimeMillis();
            if (!Bukkit.getOnlinePlayers().isEmpty() || !active.getAsBoolean()) {
                emptySince[0] = now;
                return;
            }
            if (now - emptySince[0] >= limit) {
                plugin.getLogger().info("Empty for " + minutes + " minutes - shutting down");
                Bukkit.getServer().shutdown();
            }
        }, CHECK_TICKS, CHECK_TICKS);
    }
}
