package de.fel1x.teamcrimx.bedwars.stats;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import org.bson.Document;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Database access of BedWars ({@code bedwars} collection). Counters are changed with {@code $inc}
 * the moment something happens. All methods block.
 */
public final class StatsService {

    public static final String KILLS = "kills";
    public static final String DEATHS = "deaths";
    public static final String BEDS_DESTROYED = "bedsDestroyed";
    public static final String GAMES_PLAYED = "gamesPlayed";
    public static final String GAMES_WON = "gamesWon";

    private final MongoDB mongoDB = CrimxAPI.get().getMongoDB();

    /**
     * Loads the statistics and creates the document on the first join.
     */
    public Stats load(UUID uniqueId, String name) {
        this.mongoDB.collection(MongoDBCollection.BEDWARS).updateOne(MongoDB.byId(uniqueId), Updates.combine(
                Updates.set("name", name),
                Updates.setOnInsert(KILLS, 0),
                Updates.setOnInsert(DEATHS, 0),
                Updates.setOnInsert(BEDS_DESTROYED, 0),
                Updates.setOnInsert(GAMES_PLAYED, 0),
                Updates.setOnInsert(GAMES_WON, 0)), new UpdateOptions().upsert(true));
        Stats stats = this.getStats(uniqueId);
        return stats != null ? stats : Stats.EMPTY;
    }

    public @Nullable Stats getStats(UUID uniqueId) {
        Document document = this.mongoDB.getDocument(uniqueId, MongoDBCollection.BEDWARS);
        if (document == null) {
            return null;
        }
        int gamesWon = number(document, GAMES_WON);
        int placement = (int) this.mongoDB.collection(MongoDBCollection.BEDWARS).countDocuments(Filters.gt(GAMES_WON, gamesWon)) + 1;
        return new Stats(number(document, KILLS), number(document, DEATHS), number(document, BEDS_DESTROYED),
                number(document, GAMES_PLAYED), gamesWon, placement);
    }

    public void increment(UUID uniqueId, String field) {
        this.mongoDB.increment(uniqueId, MongoDBCollection.BEDWARS, field, 1);
    }

    /**
     * @return unique ids of the best players, most wins first
     */
    public List<UUID> getTop(int limit) {
        return this.mongoDB.collection(MongoDBCollection.BEDWARS).find().sort(Sorts.descending(GAMES_WON)).limit(limit)
                .map(document -> UUID.fromString(document.getString("_id"))).into(new ArrayList<>());
    }

    private static int number(Document document, String key) {
        return document.get(key) instanceof Number number ? number.intValue() : 0;
    }
}
