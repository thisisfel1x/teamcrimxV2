package de.fel1x.teamcrimx.bedwars.stats;

/**
 * BedWars statistics of a player.
 *
 * @param placement position in the ranking by wins, {@code -1} if unknown
 */
public record Stats(int kills, int deaths, int bedsDestroyed, int gamesPlayed, int gamesWon, int placement) {

    public static final Stats EMPTY = new Stats(0, 0, 0, 0, 0, -1);

    public String kd() {
        return this.deaths > 0 ? String.format("%.2f", (double) this.kills / this.deaths) : String.valueOf(this.kills);
    }

    public long winRate() {
        return this.gamesPlayed > 0 ? Math.round((double) this.gamesWon / this.gamesPlayed * 100) : 0;
    }
}
