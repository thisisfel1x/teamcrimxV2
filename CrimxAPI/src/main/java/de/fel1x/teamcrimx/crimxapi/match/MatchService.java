package de.fel1x.teamcrimx.crimxapi.match;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.ReplaceOptions;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * The matches of all game servers ({@code matches}, one document per match). Game servers publish
 * their matches here, lobbies, friends and JoinMe read them. The registry lives in the database
 * instead of the cloud so that it works the same with every {@code NetworkBridge}.
 * <p>
 * Servers republish their matches regularly ({@link #HEARTBEAT_MILLIS}); entries of a server that
 * crashed are ignored after {@link #STALE_MILLIS} and removed by MongoDB later. All methods block.
 */
public final class MatchService {

    public static final long HEARTBEAT_MILLIS = 10_000L;
    public static final long STALE_MILLIS = 30_000L;

    private final MongoDB mongoDB;

    public MatchService(CrimxAPI api) {
        this.mongoDB = api.getMongoDB();
        api.async(() -> {
            var collection = this.mongoDB.collection(MongoDBCollection.MATCHES);
            collection.createIndex(Indexes.ascending("updatedAt"), new IndexOptions().expireAfter(300L, TimeUnit.SECONDS));
            collection.createIndex(Indexes.ascending("players"));
            collection.createIndex(Indexes.ascending("spectators"));
            collection.createIndex(Indexes.ascending("server"));
        });
    }

    /**
     * Replaces the matches of a server: the given ones are written, all others of the server removed.
     */
    public void publish(String server, Collection<MatchInfo> matches) {
        var collection = this.mongoDB.collection(MongoDBCollection.MATCHES);
        Date now = new Date();
        List<String> ids = new ArrayList<>();
        for (MatchInfo match : matches) {
            ids.add(match.id());
            collection.replaceOne(MongoDB.byId(match.id()), toDocument(match, now), new ReplaceOptions().upsert(true));
        }
        collection.deleteMany(Filters.and(Filters.eq("server", server), Filters.nin("_id", ids)));
    }

    /** Removes every match of a server (server stops) */
    public void removeAll(String server) {
        this.mongoDB.collection(MongoDBCollection.MATCHES).deleteMany(Filters.eq("server", server));
    }

    /** @return all current matches */
    public List<MatchInfo> all() {
        return this.find(Filters.empty());
    }

    /** @return the current matches of one task */
    public List<MatchInfo> ofTask(String task) {
        return this.find(Filters.eq("task", task));
    }

    public @Nullable MatchInfo byId(String id) {
        List<MatchInfo> matches = this.find(MongoDB.byId(id));
        return matches.isEmpty() ? null : matches.getFirst();
    }

    /** @return the match the player plays or watches, {@code null} if none */
    public @Nullable MatchInfo byPlayer(UUID uniqueId) {
        String id = uniqueId.toString();
        List<MatchInfo> matches = this.find(Filters.or(Filters.eq("players", id), Filters.eq("spectators", id)));
        return matches.isEmpty() ? null : matches.getFirst();
    }

    /**
     * @param server the server the player is on, {@code null} if offline
     * @return what players see as location: the match the player is in, else the server
     */
    public @Nullable String locationOf(UUID uniqueId, @Nullable String server) {
        if (server == null) {
            return null;
        }
        MatchInfo match = this.byPlayer(uniqueId);
        return match != null ? match.id() : server;
    }

    private List<MatchInfo> find(Bson filter) {
        Bson fresh = Filters.gt("updatedAt", new Date(System.currentTimeMillis() - STALE_MILLIS));
        List<MatchInfo> matches = new ArrayList<>();
        for (Document document : this.mongoDB.collection(MongoDBCollection.MATCHES).find(Filters.and(filter, fresh))) {
            matches.add(fromDocument(document));
        }
        return matches;
    }

    private static Document toDocument(MatchInfo match, Date now) {
        return new Document("_id", match.id())
                .append("server", match.server())
                .append("task", match.task())
                .append("variant", match.variant())
                .append("map", match.map())
                .append("state", match.state().name())
                .append("players", match.players().stream().map(UUID::toString).toList())
                .append("spectators", match.spectators().stream().map(UUID::toString).toList())
                .append("maxPlayers", match.maxPlayers())
                .append("motd", match.motd())
                .append("properties", new Document(match.properties()))
                .append("updatedAt", now);
    }

    private static MatchInfo fromDocument(Document document) {
        MatchState state;
        try {
            state = MatchState.valueOf(document.getString("state"));
        } catch (IllegalArgumentException | NullPointerException exception) {
            state = MatchState.LOADING;
        }
        Map<String, Object> properties = new HashMap<>();
        Document stored = document.get("properties", Document.class);
        if (stored != null) {
            stored.forEach((key, value) -> {
                if (value != null) {
                    properties.put(key, value);
                }
            });
        }
        return new MatchInfo(document.getString("_id"), document.getString("server"), document.getString("task"),
                document.get("variant", ""), document.getString("map"), state,
                uuids(document.getList("players", String.class)), uuids(document.getList("spectators", String.class)),
                document.getInteger("maxPlayers", 0), document.get("motd", ""), properties);
    }

    private static Set<UUID> uuids(@Nullable List<String> values) {
        Set<UUID> uuids = new HashSet<>();
        if (values != null) {
            for (String value : values) {
                try {
                    uuids.add(UUID.fromString(value));
                } catch (IllegalArgumentException ignored) {
                    // not written by this class
                }
            }
        }
        return uuids;
    }
}
