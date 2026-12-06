package de.fel1x.teamcrimx.bedwars.stats;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsCommand;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsRepository;

import java.util.List;

/**
 * Counters of BedWars ({@code bedwars} collection) and the {@code /stats} output.
 */
public final class BedWarsStats {

    public static final String KILLS = "kills";
    public static final String DEATHS = "deaths";
    public static final String BEDS_DESTROYED = "bedsDestroyed";
    public static final String GAMES_PLAYED = "gamesPlayed";
    public static final String GAMES_WON = "gamesWon";

    private BedWarsStats() {
    }

    public static StatsRepository createRepository() {
        return new StatsRepository(MongoDBCollection.BEDWARS, List.of(KILLS, DEATHS, BEDS_DESTROYED, GAMES_PLAYED, GAMES_WON), GAMES_WON);
    }

    public static StatsCommand createCommand(BedWars bedWars) {
        return new StatsCommand(BedWars.PREFIX, "BedWars", bedWars.getStatsService(), player -> {
            BedWarsMatch match = bedWars.getMatch(player);
            BedWarsGame game = match != null ? match.getGameOrNull() : null;
            BedWarsPlayer bedWarsPlayer = game != null ? game.get(player) : null;
            return bedWarsPlayer != null && bedWarsPlayer.isLoaded() ? bedWarsPlayer.getStats() : null;
        }, List.of(
                new StatsCommand.Line("Kills", stats -> stats.get(KILLS)),
                new StatsCommand.Line("Tode", stats -> stats.get(DEATHS)),
                new StatsCommand.Line("K/D", stats -> stats.ratio(KILLS, DEATHS)),
                new StatsCommand.Line("Zerstörte Betten", stats -> stats.get(BEDS_DESTROYED)),
                new StatsCommand.Line("Gespielte Spiele", stats -> stats.get(GAMES_PLAYED)),
                new StatsCommand.Line("Gewonnene Spiele", stats -> stats.get(GAMES_WON)),
                new StatsCommand.Line("Siegeswahrscheinlichkeit", stats -> stats.percent(GAMES_WON, GAMES_PLAYED) + "%")));
    }
}
