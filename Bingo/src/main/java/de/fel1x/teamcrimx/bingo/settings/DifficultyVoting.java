package de.fel1x.teamcrimx.bingo.settings;

import de.fel1x.teamcrimx.bingo.item.BingoDifficulty;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Vote for the difficulty of the round; players with permission can force one.
 */
public final class DifficultyVoting {

    private final Map<UUID, BingoDifficulty> votes = new HashMap<>();
    private @Nullable BingoDifficulty forced;

    public void vote(UUID uniqueId, BingoDifficulty difficulty) {
        this.votes.put(uniqueId, difficulty);
    }

    public void remove(UUID uniqueId) {
        this.votes.remove(uniqueId);
    }

    public @Nullable BingoDifficulty getVote(UUID uniqueId) {
        return this.votes.get(uniqueId);
    }

    public int getVotes(BingoDifficulty difficulty) {
        return (int) this.votes.values().stream().filter(difficulty::equals).count();
    }

    public @Nullable BingoDifficulty getForced() {
        return this.forced;
    }

    /**
     * Cycles the forced difficulty: none, easy, normal, hard, none, ...
     */
    public void cycleForced() {
        BingoDifficulty[] values = BingoDifficulty.values();
        this.forced = this.forced == null ? values[0]
                : this.forced.ordinal() + 1 < values.length ? values[this.forced.ordinal() + 1] : null;
    }

    /**
     * @return the forced difficulty, else the one with most votes (random among ties), normal without votes
     */
    public BingoDifficulty getResult() {
        if (this.forced != null) {
            return this.forced;
        }
        Map<BingoDifficulty, Integer> counts = new EnumMap<>(BingoDifficulty.class);
        this.votes.values().forEach(difficulty -> counts.merge(difficulty, 1, Integer::sum));
        if (counts.isEmpty()) {
            return BingoDifficulty.NORMAL;
        }
        int highest = counts.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        BingoDifficulty[] winners = counts.entrySet().stream().filter(entry -> entry.getValue() == highest)
                .map(Map.Entry::getKey).toArray(BingoDifficulty[]::new);
        return winners[ThreadLocalRandom.current().nextInt(winners.length)];
    }
}
