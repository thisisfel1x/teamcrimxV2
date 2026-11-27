package de.fel1x.teamcrimx.bingo.stats;

/**
 * Bingo statistics of a player.
 *
 * @param placement position in the ranking by wins, {@code -1} if unknown
 */
public record Stats(int itemsPickedUp, int itemsCrafted, int gamesPlayed, int gamesWon, int placement) {

    public static final Stats EMPTY = new Stats(0, 0, 0, 0, -1);

    public long winRate() {
        return this.gamesPlayed > 0 ? Math.round((double) this.gamesWon / this.gamesPlayed * 100) : 0;
    }
}
