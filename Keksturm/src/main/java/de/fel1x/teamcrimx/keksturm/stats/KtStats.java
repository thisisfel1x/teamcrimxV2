package de.fel1x.teamcrimx.keksturm.stats;

import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsCommand;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsRepository;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;

import java.util.List;

/**
 * Counters of Keksturm ({@code keksturm} collection) and the {@code /stats} output. Kills and deaths
 * are not counted on purpose: fighting is not the goal of the game.
 */
public final class KtStats {

    public static final String COOKIES_COLLECTED = "cookiesCollected";
    public static final String GAMES_PLAYED = "gamesPlayed";
    public static final String GAMES_WON = "gamesWon";

    private KtStats() {
    }

    public static StatsRepository createRepository() {
        return new StatsRepository(MongoDBCollection.KEKSTURM, List.of(COOKIES_COLLECTED, GAMES_PLAYED, GAMES_WON), GAMES_WON);
    }

    public static StatsCommand createCommand(Keksturm plugin) {
        return new StatsCommand(Keksturm.PREFIX, "Keksturm", plugin.getStatsService(), player -> {
            KtMatch match = plugin.getMatch(player);
            KtGame game = match != null ? match.getGameOrNull() : null;
            KtPlayer ktPlayer = game != null ? game.get(player) : null;
            return ktPlayer != null && ktPlayer.isLoaded() ? ktPlayer.getStats() : null;
        }, List.of(
                new StatsCommand.Line("Gesammelte Cookies", stats -> stats.get(COOKIES_COLLECTED)),
                new StatsCommand.Line("Gespielte Spiele", stats -> stats.get(GAMES_PLAYED)),
                new StatsCommand.Line("Gewonnene Spiele", stats -> stats.get(GAMES_WON)),
                new StatsCommand.Line("Siegeswahrscheinlichkeit", stats -> stats.percent(GAMES_WON, GAMES_PLAYED) + "%")));
    }
}
