package de.fel1x.teamcrimx.crimxpaper.game.vote;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A vote of the waiting lobby (e.g. for the game duration). Every player has one vote; players
 * with permission can force an option instead. Main thread only.
 *
 * @param <T> the options
 */
public final class Voting<T> {

    private final List<T> options;
    private final T fallback;
    private final Map<UUID, T> votes = new HashMap<>();
    private @Nullable T forced;

    /**
     * @param options  all options in display order
     * @param fallback result while nobody voted
     */
    public Voting(List<T> options, T fallback) {
        if (options.isEmpty()) {
            throw new IllegalArgumentException("A voting needs at least one option");
        }
        this.options = List.copyOf(options);
        this.fallback = fallback;
    }

    public List<T> getOptions() {
        return this.options;
    }

    /** @return the previous vote of the player, {@code null} if it is the first one */
    public @Nullable T vote(UUID uniqueId, T option) {
        return this.votes.put(uniqueId, option);
    }

    /** @return the removed vote, {@code null} if the player had not voted */
    public @Nullable T remove(UUID uniqueId) {
        return this.votes.remove(uniqueId);
    }

    public @Nullable T getVote(UUID uniqueId) {
        return this.votes.get(uniqueId);
    }

    public int getVotes(T option) {
        return (int) this.votes.values().stream().filter(option::equals).count();
    }

    public @Nullable T getForced() {
        return this.forced;
    }

    /**
     * Cycles the forced option: none, first, second, ..., none.
     */
    public void cycleForced() {
        int index = this.forced == null ? -1 : this.options.indexOf(this.forced);
        this.forced = index + 1 < this.options.size() ? this.options.get(index + 1) : null;
    }

    /**
     * @return the forced option, else the one with most votes (random among ties), the fallback without votes
     */
    public T getResult() {
        if (this.forced != null) {
            return this.forced;
        }
        Map<T, Integer> counts = new LinkedHashMap<>();
        this.votes.values().forEach(option -> counts.merge(option, 1, Integer::sum));
        if (counts.isEmpty()) {
            return this.fallback;
        }
        int highest = counts.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<T> winners = counts.entrySet().stream().filter(entry -> entry.getValue() == highest)
                .map(Map.Entry::getKey).toList();
        return winners.get(ThreadLocalRandom.current().nextInt(winners.size()));
    }

    /**
     * @return the forced option or the option currently in front (the fallback on a tie or without
     * votes) - for displays, unlike {@link #getResult()} it never picks randomly
     */
    public T getLeading() {
        if (this.forced != null) {
            return this.forced;
        }
        T leading = this.fallback;
        int highest = 0;
        boolean tie = false;
        for (T option : this.options) {
            int votes = this.getVotes(option);
            if (votes > highest) {
                leading = option;
                highest = votes;
                tie = false;
            } else if (votes == highest && votes > 0) {
                tie = true;
            }
        }
        return tie ? this.fallback : leading;
    }
}
