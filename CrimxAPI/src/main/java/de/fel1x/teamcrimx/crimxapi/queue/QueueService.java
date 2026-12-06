package de.fel1x.teamcrimx.crimxapi.queue;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.Sorts;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import org.bson.Document;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The network wide queue of the quick join ({@code queue}, one document per waiting player).
 * Every lobby adds its own players; which lobby hands out the places and starts servers is decided
 * with {@link MongoDB#tryClaim}. All methods block.
 */
public final class QueueService {

    private final MongoDB mongoDB;

    public QueueService(CrimxAPI api) {
        this.mongoDB = api.getMongoDB();
    }

    /** Puts a player into the queue of a variant, replacing an older entry */
    public void join(QueueEntry entry) {
        Document document = new Document("_id", entry.uniqueId().toString())
                .append("variant", entry.variant())
                .append("size", entry.size())
                .append("lobby", entry.lobby())
                .append("since", entry.since());
        this.mongoDB.collection(MongoDBCollection.QUEUE).replaceOne(MongoDB.byId(entry.uniqueId()), document,
                new ReplaceOptions().upsert(true));
    }

    /**
     * Removes a player from the queue. Also used to take a player out before connecting them: only
     * the caller that gets {@code true} may do so.
     *
     * @return {@code false} if the player was not (or no longer) waiting
     */
    public boolean remove(UUID uniqueId) {
        return this.mongoDB.collection(MongoDBCollection.QUEUE).deleteOne(MongoDB.byId(uniqueId)).getDeletedCount() > 0;
    }

    /** @return the entries of the given players that are still waiting */
    public Map<UUID, QueueEntry> get(Collection<UUID> uniqueIds) {
        Map<UUID, QueueEntry> entries = new HashMap<>();
        if (uniqueIds.isEmpty()) {
            return entries;
        }
        List<String> ids = uniqueIds.stream().map(UUID::toString).toList();
        for (Document document : this.mongoDB.collection(MongoDBCollection.QUEUE).find(Filters.in("_id", ids))) {
            QueueEntry entry = fromDocument(document);
            entries.put(entry.uniqueId(), entry);
        }
        return entries;
    }

    /** @return all entries of a variant, the longest waiting first */
    public List<QueueEntry> entries(String variant) {
        List<QueueEntry> entries = new ArrayList<>();
        for (Document document : this.mongoDB.collection(MongoDBCollection.QUEUE)
                .find(Filters.eq("variant", variant)).sort(Sorts.ascending("since"))) {
            entries.add(fromDocument(document));
        }
        return entries;
    }

    /** @return the waiting players (party members included) per variant, only variants somebody waits for */
    public Map<String, Integer> countPlayers() {
        Map<String, Integer> counts = new HashMap<>();
        for (Document document : this.mongoDB.collection(MongoDBCollection.QUEUE).find()) {
            counts.merge(document.getString("variant"), document.getInteger("size", 1), Integer::sum);
        }
        return counts;
    }

    private static QueueEntry fromDocument(Document document) {
        return new QueueEntry(UUID.fromString(document.getString("_id")), document.getString("variant"),
                document.getInteger("size", 1), document.getString("lobby"),
                document.get("since") instanceof Number since ? since.longValue() : 0L);
    }
}
