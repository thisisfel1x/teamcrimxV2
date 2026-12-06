package de.fel1x.teamcrimx.bingo.stats;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.game.BingoPlayer;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsCommand;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsRepository;

import java.util.List;

/**
 * Counters of Bingo ({@code bingo} collection) and the {@code /stats} output.
 */
public final class BingoStats {

    public static final String ITEMS_PICKED_UP = "itemsPickedUp";
    public static final String ITEMS_CRAFTED = "itemsCrafted";
    public static final String GAMES_PLAYED = "gamesPlayed";
    public static final String GAMES_WON = "gamesWon";

    private BingoStats() {
    }

    public static StatsRepository createRepository() {
        return new StatsRepository(MongoDBCollection.BINGO, List.of(ITEMS_PICKED_UP, ITEMS_CRAFTED, GAMES_PLAYED, GAMES_WON), GAMES_WON);
    }

    public static StatsCommand createCommand(Bingo bingo) {
        return new StatsCommand(Prefix.BINGO, "Bingo", bingo.getStatsService(), player -> {
            BingoMatch match = bingo.getMatch(player);
            BingoPlayer bingoPlayer = match != null ? match.getPlayer(player) : null;
            return bingoPlayer != null && bingoPlayer.isLoaded() ? bingoPlayer.getStats() : null;
        }, List.of(
                new StatsCommand.Line("Items aufgesammelt", stats -> stats.get(ITEMS_PICKED_UP)),
                new StatsCommand.Line("Items gecraftet", stats -> stats.get(ITEMS_CRAFTED)),
                new StatsCommand.Line("Gespielte Spiele", stats -> stats.get(GAMES_PLAYED)),
                new StatsCommand.Line("Gewonnene Spiele", stats -> stats.get(GAMES_WON)),
                new StatsCommand.Line("Siegeswahrscheinlichkeit", stats -> stats.percent(GAMES_WON, GAMES_PLAYED) + "%")));
    }
}
