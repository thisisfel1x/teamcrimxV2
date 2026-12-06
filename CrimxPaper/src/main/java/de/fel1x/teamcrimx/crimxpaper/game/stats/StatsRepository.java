package de.fel1x.teamcrimx.crimxpaper.game.stats;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.nick.Nick;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Counters of one game in its own collection ({@code { _id, name, <counter>: int, ... }}).
 * Counters are changed with {@code $inc} the moment something happens, so a crash or a second
 * server never overwrites statistics with stale values. All methods block.
 */
public final class StatsRepository {

    private final MongoDB mongoDB = CrimxAPI.get().getMongoDB();
    private final MongoDBCollection collection;
    private final List<String> counters;
    private final String rankingField;

    /**
     * @param counters     all counters of the game
     * @param rankingField counter the ranking and the top players are sorted by
     */
    public StatsRepository(MongoDBCollection collection, List<String> counters, String rankingField) {
        this.collection = collection;
        this.counters = List.copyOf(counters);
        this.rankingField = rankingField;
        // the ranking counts all players with a higher value - without index that reads the whole collection
        CrimxAPI.get().async(() -> {
            this.mongoDB.collection(collection).createIndex(Indexes.descending(rankingField));
        });
    }

    /**
     * Updates the name, creates the document on the first join and returns it.
     *
     * @param extraOnInsert further fields set only when the document is created
     */
    public Document loadDocument(UUID uniqueId, String name, Bson... extraOnInsert) {
        // a nicked player is stored under the real name
        Nick nick = CrimxPaper.getInstance().getNickManager().get(uniqueId);
        List<Bson> updates = new ArrayList<>();
        updates.add(Updates.set("name", nick != null ? nick.realName() : name));
        this.counters.forEach(counter -> updates.add(Updates.setOnInsert(counter, 0)));
        updates.addAll(List.of(extraOnInsert));
        this.mongoDB.collection(this.collection).updateOne(MongoDB.byId(uniqueId), Updates.combine(updates), new UpdateOptions().upsert(true));
        Document document = this.mongoDB.getDocument(uniqueId, this.collection);
        return document != null ? document : new Document();
    }

    /** Loads (and creates) the statistics of a joining player */
    public PlayerStats load(UUID uniqueId, String name) {
        return this.toStats(this.loadDocument(uniqueId, name));
    }

    /** @return the statistics of any player, {@code null} if they never played the game */
    public @Nullable PlayerStats get(UUID uniqueId) {
        Document document = this.mongoDB.getDocument(uniqueId, this.collection);
        return document != null ? this.toStats(document) : null;
    }

    public void increment(UUID uniqueId, String counter) {
        this.mongoDB.increment(uniqueId, this.collection, counter, 1);
    }

    public void increment(UUID uniqueId, String counter, int amount) {
        if (amount != 0) {
            this.mongoDB.increment(uniqueId, this.collection, counter, amount);
        }
    }

    /** @return unique ids of the best players */
    public List<UUID> getTop(int limit) {
        return this.mongoDB.collection(this.collection).find().sort(Sorts.descending(this.rankingField)).limit(limit)
                .map(document -> UUID.fromString(document.getString("_id"))).into(new ArrayList<>());
    }

    public PlayerStats toStats(Document document) {
        Map<String, Integer> values = new HashMap<>();
        for (String counter : this.counters) {
            values.put(counter, document.get(counter) instanceof Number number ? number.intValue() : 0);
        }
        // position = number of players with a higher value + 1
        int placement = document.isEmpty() ? -1 : (int) this.mongoDB.collection(this.collection)
                .countDocuments(Filters.gt(this.rankingField, values.get(this.rankingField))) + 1;
        return new PlayerStats(values, placement);
    }
}
