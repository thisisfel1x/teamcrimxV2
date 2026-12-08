package de.fel1x.teamcrimx.crimxapi.database;

import com.mongodb.ConnectionString;
import com.mongodb.ErrorCategory;
import com.mongodb.MongoClientSettings;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxConfig;
import org.bson.Document;
import org.bson.UuidRepresentation;
import org.bson.conversions.Bson;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Thin wrapper around the one MongoDB client of this JVM.
 * <p>
 * Every helper addresses documents by their {@code _id} (the player's UUID as string) and uses
 * atomic update operators, so concurrent writers can never overwrite each other's changes.
 * All methods block - run them off the main thread.
 */
public final class MongoDB {

    private final MongoClient mongoClient;
    private final MongoDatabase networkDatabase;
    private final Map<MongoDBCollection, MongoCollection<Document>> collections = new EnumMap<>(MongoDBCollection.class);

    public MongoDB(CrimxConfig config) {
        MongoClientSettings settings = MongoClientSettings.builder()
                .applyConnectionString(new ConnectionString(config.mongoUri()))
                .uuidRepresentation(UuidRepresentation.STANDARD)
                .applicationName("teamcrimx")
                .applyToClusterSettings(builder -> builder.serverSelectionTimeout(5, TimeUnit.SECONDS))
                .build();

        this.mongoClient = MongoClients.create(settings);
        this.networkDatabase = this.mongoClient.getDatabase(config.databaseName());

        for (MongoDBCollection collection : MongoDBCollection.values()) {
            this.collections.put(collection, this.networkDatabase.getCollection(collection.getCollectionName()));
        }
    }

    public void close() {
        this.mongoClient.close();
    }

    /**
     * The client itself - only for libraries which need it (e.g. the slime world loader).
     * Never close it.
     */
    public MongoClient getClient() {
        return this.mongoClient;
    }

    public MongoDatabase getNetworkDatabase() {
        return this.networkDatabase;
    }

    public MongoCollection<Document> collection(MongoDBCollection collection) {
        return this.collections.get(collection);
    }

    public static Bson byId(UUID uuid) {
        return Filters.eq("_id", uuid.toString());
    }

    public static Bson byId(String id) {
        return Filters.eq("_id", id);
    }

    // ---------------------------------------------------------------- read

    public @Nullable Document getDocument(UUID uuid, MongoDBCollection collection) {
        return this.collection(collection).find(byId(uuid)).first();
    }

    public boolean exists(UUID uuid, MongoDBCollection collection) {
        return this.collection(collection).countDocuments(byId(uuid)) > 0;
    }

    public @Nullable Object getValue(UUID uuid, MongoDBCollection collection, String key) {
        Document found = this.getDocument(uuid, collection);
        return found != null ? found.get(key) : null;
    }

    public <T> T getValue(UUID uuid, MongoDBCollection collection, String key, T defaultValue) {
        Document found = this.getDocument(uuid, collection);
        return found != null ? found.get(key, defaultValue) : defaultValue;
    }

    /**
     * @return a mutable copy of the string list stored at {@code key}, never {@code null}
     */
    public List<String> getStringList(UUID uuid, MongoDBCollection collection, String key) {
        Document found = this.getDocument(uuid, collection);
        return stringList(found, key);
    }

    public static List<String> stringList(@Nullable Document document, String key) {
        List<String> result = new ArrayList<>();
        if (document == null || !(document.get(key) instanceof List<?> list)) {
            return result;
        }
        for (Object entry : list) {
            if (entry != null) {
                result.add(entry.toString());
            }
        }
        return result;
    }

    // ---------------------------------------------------------------- write

    /**
     * @return {@code false} if a document with the same id already exists
     */
    public boolean insert(Document document, MongoDBCollection collection) {
        try {
            this.collection(collection).insertOne(document);
            return true;
        } catch (MongoWriteException exception) {
            if (exception.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) {
                return false;
            }
            throw exception;
        }
    }

    /**
     * Sets a single field of an existing document.
     *
     * @return {@code true} if the document exists
     */
    public boolean set(UUID uuid, MongoDBCollection collection, String key, @Nullable Object value) {
        return this.collection(collection).updateOne(byId(uuid), Updates.set(key, value)).getMatchedCount() > 0;
    }

    /**
     * Sets multiple fields of an existing document.
     */
    public boolean set(UUID uuid, MongoDBCollection collection, Document values) {
        if (values.isEmpty()) {
            return true;
        }
        return this.collection(collection).updateOne(byId(uuid), new Document("$set", values)).getMatchedCount() > 0;
    }

    /**
     * Atomically adds {@code amount} to a numeric field (creates the document if necessary).
     */
    public void increment(UUID uuid, MongoDBCollection collection, String key, Number amount) {
        this.collection(collection).updateOne(byId(uuid), Updates.inc(key, amount), new UpdateOptions().upsert(true));
    }

    /**
     * Applies an update to an existing document.
     */
    public boolean update(UUID uuid, MongoDBCollection collection, Bson update) {
        return this.collection(collection).updateOne(byId(uuid), update).getMatchedCount() > 0;
    }

    /**
     * Applies an update and creates the document if it does not exist yet.
     */
    public void upsert(UUID uuid, MongoDBCollection collection, Bson update) {
        this.collection(collection).updateOne(byId(uuid), update, new UpdateOptions().upsert(true));
    }

    public @Nullable Document findAndUpdate(Bson filter, MongoDBCollection collection, Bson update) {
        return this.collection(collection).findOneAndUpdate(filter, update,
                new FindOneAndUpdateOptions().returnDocument(ReturnDocument.AFTER));
    }

    /**
     * Network wide "only once" guard. the cloud delivers player events to every running server;
     * the first service that claims {@code key} wins, all others get {@code false} for the
     * next {@code windowMillis} milliseconds.
     */
    public boolean tryClaim(String key, long windowMillis) {
        long now = System.currentTimeMillis();
        try {
            return this.collection(MongoDBCollection.CLAIMS).updateOne(
                    Filters.and(byId(key), Filters.lt("at", now - windowMillis)),
                    Updates.set("at", now),
                    new UpdateOptions().upsert(true)).wasAcknowledged();
        } catch (MongoWriteException exception) {
            if (exception.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) {
                return false; // somebody else claimed it within the window
            }
            throw exception;
        }
    }

    /** Frees a claim before its window ends */
    public void releaseClaim(String key) {
        this.collection(MongoDBCollection.CLAIMS).deleteOne(byId(key));
    }
}
