package de.fel1x.teamcrimx.crimxapi.user;

import com.mongodb.client.model.Collation;
import com.mongodb.client.model.CollationStrength;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Access to the {@code users} collection (one document per player who ever joined the network).
 */
public final class UserService {

    /** names compare without case, like Minecraft does */
    private static final Collation NAME_COLLATION = Collation.builder().locale("en")
            .collationStrength(CollationStrength.SECONDARY).build();

    private final MongoDB mongoDB;
    private final AtomicBoolean nameIndex = new AtomicBoolean();

    public UserService(CrimxAPI api) {
        this.mongoDB = api.getMongoDB();
    }

    /**
     * @return the unique id of the player who last joined with this name (any case), {@code null} if unknown
     */
    public @Nullable UUID findUniqueId(String name) {
        if (this.nameIndex.compareAndSet(false, true)) {
            this.mongoDB.collection(MongoDBCollection.USERS)
                    .createIndex(Indexes.ascending("name"), new IndexOptions().collation(NAME_COLLATION));
        }
        Document document = this.mongoDB.collection(MongoDBCollection.USERS)
                .find(Filters.eq("name", name)).collation(NAME_COLLATION)
                .sort(Sorts.descending("lastJoin")).first();
        return document != null ? UUID.fromString(document.getString("_id")) : null;
    }

    public @Nullable NetworkUser find(UUID uniqueId) {
        Document document = this.mongoDB.getDocument(uniqueId, MongoDBCollection.USERS);
        return document != null ? NetworkUser.fromDocument(document) : null;
    }

    /**
     * Creates the user document on the first join and keeps name, skin and last join up to date.
     * One atomic upsert - safe to call from several servers at the same time.
     *
     * @param skinTexture   base64 texture value, {@code null} if the profile has no textures
     * @param skinSignature signature of the texture, {@code null} if the profile has no textures
     * @return {@code true} if the player joined the network for the first time
     */
    public boolean loadOrCreate(UUID uniqueId, String name, @Nullable String skinTexture, @Nullable String skinSignature) {
        long now = System.currentTimeMillis();

        List<Bson> updates = new ArrayList<>(List.of(
                Updates.set("name", name),
                Updates.set("lastJoin", now),
                Updates.setOnInsert("coins", 0),
                Updates.setOnInsert("firstJoin", now),
                Updates.setOnInsert("onlinetime", 0L),
                Updates.setOnInsert("lastJoinMe", 0L),
                Updates.setOnInsert("currentClan", null),
                Updates.setOnInsert("nick", false)));

        if (skinTexture != null && skinSignature != null) {
            updates.add(Updates.set("skinTexture", skinTexture));
            updates.add(Updates.set("skinSignature", skinSignature));
        } else {
            updates.add(Updates.setOnInsert("skinTexture", ""));
            updates.add(Updates.setOnInsert("skinSignature", ""));
        }

        return this.mongoDB.collection(MongoDBCollection.USERS)
                .updateOne(MongoDB.byId(uniqueId), Updates.combine(updates),
                        new com.mongodb.client.model.UpdateOptions().upsert(true))
                .getUpsertedId() != null;
    }

    public void addOnlineTime(UUID uniqueId, long millis) {
        this.mongoDB.update(uniqueId, MongoDBCollection.USERS, Updates.inc("onlinetime", millis));
    }

    public void setLastJoinMe(UUID uniqueId, long timestamp) {
        this.mongoDB.set(uniqueId, MongoDBCollection.USERS, "lastJoinMe", timestamp);
    }
}
