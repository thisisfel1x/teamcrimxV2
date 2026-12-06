package de.fel1x.teamcrimx.forceitembattle.stats;

import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsCommand;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsRepository;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.FibPlayer;

import java.util.List;

/**
 * Counters of ForceItemBattle ({@code forceitembattle} collection) and the {@code /stats} output.
 */
public final class FibStats {

    /** Items the team of the player found (without jokers), added at the end of the round */
    public static final String ITEMS_FOUND = "itemsFound";
    public static final String JOKERS_USED = "jokersUsed";
    public static final String GAMES_PLAYED = "gamesPlayed";
    public static final String GAMES_WON = "gamesWon";

    private FibStats() {
    }

    public static StatsRepository createRepository() {
        return new StatsRepository(MongoDBCollection.FORCE_ITEM_BATTLE,
                List.of(ITEMS_FOUND, JOKERS_USED, GAMES_PLAYED, GAMES_WON), GAMES_WON);
    }

    public static StatsCommand createCommand(ForceItemBattle plugin) {
        return new StatsCommand(Prefix.FORCE_ITEM_BATTLE, "ForceItemBattle", plugin.getStatsService(), player -> {
            FibPlayer fibPlayer = plugin.getGame().get(player);
            return fibPlayer != null && fibPlayer.isLoaded() ? fibPlayer.getStats() : null;
        }, List.of(
                new StatsCommand.Line("Gefundene Items", stats -> stats.get(ITEMS_FOUND)),
                new StatsCommand.Line("Eingesetzte Joker", stats -> stats.get(JOKERS_USED)),
                new StatsCommand.Line("Gespielte Spiele", stats -> stats.get(GAMES_PLAYED)),
                new StatsCommand.Line("Gewonnene Spiele", stats -> stats.get(GAMES_WON)),
                new StatsCommand.Line("Siegeswahrscheinlichkeit", stats -> stats.percent(GAMES_WON, GAMES_PLAYED) + "%")));
    }
}
