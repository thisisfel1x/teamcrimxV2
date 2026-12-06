package de.fel1x.teamcrimx.mlgwars.stats;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import de.fel1x.teamcrimx.mlgwars.kit.rework.KitRegistry;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.stats.PlayerStats;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsCommand;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsRepository;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Database access of MlgWars ({@code mlgwars} and {@code mlgwars_tournament} collections).
 * <pre>{@code
 * { _id, name, kills, deaths, gamesPlayed, gamesWon, selectedKit, <KIT>: bought?, ... }
 * }</pre>
 * Counters are changed with {@code $inc} the moment something happens, so a crash or a second
 * server never overwrites statistics with stale values. All methods block.
 */
public final class StatsService {

    public static final String KILLS = "kills";
    public static final String DEATHS = "deaths";
    public static final String GAMES_PLAYED = "gamesPlayed";
    public static final String GAMES_WON = "gamesWon";
    public static final String POINTS = "points";

    private final MongoDB mongoDB = CrimxAPI.get().getMongoDB();
    private final StatsRepository repository = new StatsRepository(MongoDBCollection.MLGWARS,
            List.of(KILLS, DEATHS, GAMES_PLAYED, GAMES_WON), GAMES_WON);

    /**
     * Everything MlgWars knows about a player.
     */
    public record PlayerData(PlayerStats stats, Set<KitRegistry> boughtKits, KitRegistry selectedKit) {
    }

    /**
     * Loads the player with one query and creates the document on the first join.
     *
     * @param allKits whether the player owns every kit by permission
     */
    public PlayerData load(UUID uniqueId, String name, boolean allKits) {
        Document document = this.repository.loadDocument(uniqueId, name,
                Updates.setOnInsert("selectedKit", KitRegistry.STARTER.name()));

        Set<KitRegistry> bought = EnumSet.of(KitRegistry.STARTER);
        for (KitRegistry kit : KitRegistry.values()) {
            if (allKits || Boolean.TRUE.equals(document.get(kit.name()))) {
                bought.add(kit);
            }
        }

        KitRegistry selected = KitRegistry.byName(document.getString("selectedKit"));
        if (selected == null || !bought.contains(selected)) {
            selected = KitRegistry.STARTER;
        }
        return new PlayerData(this.repository.toStats(document), bought, selected);
    }

    public StatsRepository getRepository() {
        return this.repository;
    }

    public void increment(UUID uniqueId, String field) {
        this.repository.increment(uniqueId, field);
    }

    public void addTournamentPoints(UUID uniqueId, String name, int points) {
        this.mongoDB.upsert(uniqueId, MongoDBCollection.MLGWARS_TOURNAMENT,
                Updates.combine(Updates.set("name", name), Updates.inc(POINTS, points)));
    }

    public void setSelectedKit(UUID uniqueId, KitRegistry kit) {
        this.mongoDB.set(uniqueId, MongoDBCollection.MLGWARS, "selectedKit", kit.name());
    }

    public void unlockKit(UUID uniqueId, KitRegistry kit) {
        this.mongoDB.set(uniqueId, MongoDBCollection.MLGWARS, kit.name(), true);
    }

    /**
     * @return the tournament ranking, most points first
     */
    public List<Document> getTournamentTop(int limit) {
        return this.mongoDB.collection(MongoDBCollection.MLGWARS_TOURNAMENT).find()
                .sort(Sorts.descending(POINTS)).limit(limit).into(new ArrayList<>());
    }

    /** {@code /stats} */
    public StatsCommand createCommand(MlgWars mlgWars) {
        return new StatsCommand(Prefix.MLGWARS, "MlgWars", this.repository, player -> {
            MlgWarsMatch match = mlgWars.getMatch(player);
            GamePlayer gamePlayer = match != null ? match.getData().get(player) : null;
            return gamePlayer != null && gamePlayer.isLoaded() ? gamePlayer.getStats() : null;
        }, List.of(
                new StatsCommand.Line("Kills", stats -> stats.get(KILLS)),
                new StatsCommand.Line("Deaths", stats -> stats.get(DEATHS)),
                new StatsCommand.Line("K/D", stats -> stats.ratio(KILLS, DEATHS)),
                new StatsCommand.Line("Gespielte Spiele", stats -> stats.get(GAMES_PLAYED)),
                new StatsCommand.Line("Gewonnene Spiele", stats -> stats.get(GAMES_WON)),
                new StatsCommand.Line("Siegeswahrscheinlichkeit", stats -> stats.percent(GAMES_WON, GAMES_PLAYED) + "%")));
    }
}
