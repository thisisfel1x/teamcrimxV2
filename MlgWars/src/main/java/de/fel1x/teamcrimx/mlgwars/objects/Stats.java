package de.fel1x.teamcrimx.mlgwars.objects;

/**
 * MlgWars statistics of a player.
 *
 * @param placement position in the ranking by wins, {@code -1} if unknown
 */
public record Stats(int kills, int deaths, int gamesPlayed, int gamesWon, int placement) {

    public static final Stats EMPTY = new Stats(0, 0, 0, 0, -1);

    public double kd() {
        return this.deaths > 0 ? Math.round((double) this.kills / this.deaths * 100) / 100.0 : this.kills;
    }

    public long winRate() {
        return this.gamesPlayed > 0 ? Math.round((double) this.gamesWon / this.gamesPlayed * 100) : 0;
    }
}
