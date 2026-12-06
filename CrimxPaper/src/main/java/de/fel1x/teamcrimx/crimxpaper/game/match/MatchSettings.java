package de.fel1x.teamcrimx.crimxpaper.game.match;

import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.Nullable;

/**
 * Limits of the matches of one server, from the {@code matches} section of the game config.
 * The maximum can be changed at runtime ({@code /match max}).
 */
public final class MatchSettings {

    private volatile int max;
    private final double minTps;
    private final int recycleAfter;
    private final int recycleHours;
    private final int emptyCloseSeconds;
    private final String lobbyTask;

    public MatchSettings(int max, double minTps, int recycleAfter, int recycleHours, int emptyCloseSeconds, String lobbyTask) {
        this.max = Math.max(1, max);
        this.minTps = minTps;
        this.recycleAfter = recycleAfter;
        this.recycleHours = recycleHours;
        this.emptyCloseSeconds = emptyCloseSeconds;
        this.lobbyTask = lobbyTask;
    }

    /**
     * @param section  the {@code matches} section, {@code null} for the defaults
     * @param lobbyTask task of the lobbies players are sent to after a match
     */
    public static MatchSettings fromConfig(@Nullable ConfigurationSection section, String lobbyTask) {
        if (section == null) {
            return new MatchSettings(4, 18.0, 20, 12, 60, lobbyTask);
        }
        return new MatchSettings(section.getInt("max", 4), section.getDouble("min-tps", 18.0),
                section.getInt("recycle-after", 20), section.getInt("recycle-hours", 12),
                section.getInt("empty-close-seconds", 60), lobbyTask);
    }

    public int max() {
        return this.max;
    }

    public void setMax(int max) {
        this.max = Math.max(1, max);
    }

    /** no new matches below this TPS (one minute average), 0 switches the check off */
    public double minTps() {
        return this.minTps;
    }

    /** the server stops taking new matches after this many, 0 = never */
    public int recycleAfter() {
        return this.recycleAfter;
    }

    /** the server stops taking new matches after this many hours, 0 = never */
    public int recycleHours() {
        return this.recycleHours;
    }

    /** a match nobody is in is closed after this many seconds */
    public int emptyCloseSeconds() {
        return this.emptyCloseSeconds;
    }

    public String lobbyTask() {
        return this.lobbyTask;
    }
}
