package de.fel1x.teamcrimx.crimxapi.match;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.ReplaceOptions;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import org.bson.Document;
import org.jetbrains.annotations.Nullable;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Assignments of players to matches ({@code match_assignments}, one document per player).
 * All methods block.
 */
public final class MatchAssignmentService {

    /** how long an assignment waits for the player to arrive */
    public static final long LIFETIME_MILLIS = 30_000L;

    private final MongoDB mongoDB;

    public MatchAssignmentService(CrimxAPI api) {
        this.mongoDB = api.getMongoDB();
        // MongoDB removes old documents by itself; the filter in take() is the exact check
        api.async(() -> this.mongoDB.collection(MongoDBCollection.MATCH_ASSIGNMENTS).createIndex(Indexes.ascending("expiresAt"),
                new IndexOptions().expireAfter(0L, TimeUnit.SECONDS)));
    }

    /** Assigns a player, replacing an older assignment */
    public void assign(UUID uniqueId, String server, String matchId, MatchRole role, String variant, Map<String, Object> properties) {
        Document document = new Document("_id", uniqueId.toString())
                .append("server", server)
                .append("matchId", matchId)
                .append("role", role.name())
                .append("variant", variant)
                .append("properties", new Document(properties))
                .append("expiresAt", new Date(System.currentTimeMillis() + LIFETIME_MILLIS));
        this.mongoDB.collection(MongoDBCollection.MATCH_ASSIGNMENTS).replaceOne(MongoDB.byId(uniqueId), document,
                new ReplaceOptions().upsert(true));
    }

    /**
     * Takes the assignment of a player who arrived on {@code server}. Only one caller gets it.
     *
     * @return {@code null} if there is none, it expired or it is meant for another server
     */
    public @Nullable MatchAssignment take(UUID uniqueId, String server) {
        Document document = this.mongoDB.collection(MongoDBCollection.MATCH_ASSIGNMENTS).findOneAndDelete(Filters.and(
                MongoDB.byId(uniqueId), Filters.eq("server", server), Filters.gt("expiresAt", new Date())));
        return document != null ? fromDocument(uniqueId, document) : null;
    }

    public void clear(UUID uniqueId) {
        this.mongoDB.collection(MongoDBCollection.MATCH_ASSIGNMENTS).deleteOne(MongoDB.byId(uniqueId));
    }

    private static MatchAssignment fromDocument(UUID uniqueId, Document document) {
        Document properties = document.get("properties", Document.class);
        Map<String, Object> map = new HashMap<>();
        if (properties != null) {
            properties.forEach((key, value) -> {
                if (value != null) {
                    map.put(key, value);
                }
            });
        }
        MatchRole role;
        try {
            role = MatchRole.valueOf(document.getString("role"));
        } catch (IllegalArgumentException | NullPointerException exception) {
            role = MatchRole.PLAY;
        }
        Date expiresAt = document.getDate("expiresAt");
        return new MatchAssignment(uniqueId, document.getString("server"), document.getString("matchId"), role,
                document.get("variant", ""), map, expiresAt != null ? expiresAt.getTime() : 0L);
    }
}
