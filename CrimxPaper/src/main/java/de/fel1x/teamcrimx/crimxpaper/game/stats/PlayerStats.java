package de.fel1x.teamcrimx.crimxpaper.game.stats;

import java.util.Map;

/**
 * Statistics of a player in one game: the counters of the game and the position in its ranking.
 *
 * @param placement position in the ranking, {@code -1} if unknown
 */
public record PlayerStats(Map<String, Integer> values, int placement) {

    public static final PlayerStats EMPTY = new PlayerStats(Map.of(), -1);

    public PlayerStats {
        values = Map.copyOf(values);
    }

    /** @return a copy with the counter raised by one (to keep the in-memory statistics current) */
    public PlayerStats increment(String field) {
        java.util.Map<String, Integer> copy = new java.util.HashMap<>(this.values);
        copy.merge(field, 1, Integer::sum);
        return new PlayerStats(copy, this.placement);
    }

    public int get(String field) {
        return this.values.getOrDefault(field, 0);
    }

    /** @return {@code part} in percent of {@code total}, e.g. the win rate */
    public long percent(String part, String total) {
        int all = this.get(total);
        return all > 0 ? Math.round((double) this.get(part) / all * 100) : 0;
    }

    /** @return {@code first / second} with two decimals, e.g. the K/D */
    public String ratio(String first, String second) {
        int divisor = this.get(second);
        return divisor > 0 ? String.format("%.2f", (double) this.get(first) / divisor) : String.valueOf(this.get(first));
    }
}
