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
import de.fel1x.teamcrimx.mlgwars.objects.Stats;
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

    /**
     * Everything MlgWars knows about a player.
     */
    public record PlayerData(Stats stats, Set<KitRegistry> boughtKits, KitRegistry selectedKit) {
    }

    /**
     * Loads the player with one query and creates the document on the first join.
     *
     * @param allKits whether the player owns every kit by permission
     */
    public PlayerData load(UUID uniqueId, String name, boolean allKits) {
        this.mongoDB.collection(MongoDBCollection.MLGWARS).updateOne(MongoDB.byId(uniqueId), Updates.combine(
                Updates.set("name", name),
                Updates.setOnInsert(KILLS, 0),
                Updates.setOnInsert(DEATHS, 0),
                Updates.setOnInsert(GAMES_PLAYED, 0),
                Updates.setOnInsert(GAMES_WON, 0),
                Updates.setOnInsert("selectedKit", KitRegistry.STARTER.name())), new UpdateOptions().upsert(true));

        Document document = this.mongoDB.getDocument(uniqueId, MongoDBCollection.MLGWARS);
        if (document == null) {
            return new PlayerData(Stats.EMPTY, EnumSet.of(KitRegistry.STARTER), KitRegistry.STARTER);
        }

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
        return new PlayerData(this.toStats(document), bought, selected);
    }

    /**
     * @return the statistics of any player or {@code null} if they never played MlgWars
     */
    public @Nullable Stats getStats(UUID uniqueId) {
        Document document = this.mongoDB.getDocument(uniqueId, MongoDBCollection.MLGWARS);
        return document != null ? this.toStats(document) : null;
    }

    public void increment(UUID uniqueId, String field) {
        this.mongoDB.increment(uniqueId, MongoDBCollection.MLGWARS, field, 1);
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
     * @return the best players, most wins first
     */
    public List<Document> getTop(int limit) {
        return this.mongoDB.collection(MongoDBCollection.MLGWARS).find()
                .sort(Sorts.descending(GAMES_WON)).limit(limit).into(new ArrayList<>());
    }

    /**
     * @return the tournament ranking, most points first
     */
    public List<Document> getTournamentTop(int limit) {
        return this.mongoDB.collection(MongoDBCollection.MLGWARS_TOURNAMENT).find()
                .sort(Sorts.descending(POINTS)).limit(limit).into(new ArrayList<>());
    }

    private Stats toStats(Document document) {
        int gamesWon = number(document, GAMES_WON);
        // position = number of players with more wins + 1 (no need to load the whole collection)
        MongoCollection<Document> collection = this.mongoDB.collection(MongoDBCollection.MLGWARS);
        Bson better = Filters.gt(GAMES_WON, gamesWon);
        int placement = (int) collection.countDocuments(better) + 1;

        return new Stats(number(document, KILLS), number(document, DEATHS), number(document, GAMES_PLAYED),
                gamesWon, placement);
    }

    private static int number(Document document, String key) {
        return document.get(key) instanceof Number number ? number.intValue() : 0;
    }
}
