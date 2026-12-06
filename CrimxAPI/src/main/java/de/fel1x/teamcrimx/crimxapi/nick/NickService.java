package de.fel1x.teamcrimx.crimxapi.nick;

import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import org.bson.Document;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Nicks: the auto nick setting of a player ({@code users.nick}), the skin pool ({@code nick_skins})
 * and the nicknames in use ({@code nicks}, one document per name, so two players never get the same
 * nick). All methods block.
 */
public final class NickService {

    private final CrimxAPI api;
    private final MongoDB mongoDB;

    public NickService(CrimxAPI api) {
        this.api = api;
        this.mongoDB = api.getMongoDB();
    }

    // ---------------------------------------------------------------- setting

    public boolean isAutoNick(UUID uniqueId) {
        return Boolean.TRUE.equals(this.mongoDB.getValue(uniqueId, MongoDBCollection.USERS, "nick"));
    }

    public void setAutoNick(UUID uniqueId, boolean enabled) {
        this.mongoDB.set(uniqueId, MongoDBCollection.USERS, "nick", enabled);
    }

    // ---------------------------------------------------------------- names

    /**
     * Reserves a nickname network wide. A name held by a player who is no longer online (e.g. after a
     * crash) is taken over.
     *
     * @return {@code false} if somebody else uses the name
     */
    public boolean claimName(String name, UUID uniqueId, String server) {
        String id = name.toLowerCase(Locale.ROOT);
        Document document = new Document("_id", id)
                .append("uuid", uniqueId.toString())
                .append("name", name)
                .append("server", server)
                .append("since", System.currentTimeMillis());
        if (this.mongoDB.insert(document, MongoDBCollection.NICKS)) {
            return true;
        }
        Document existing = this.mongoDB.collection(MongoDBCollection.NICKS).find(MongoDB.byId(id)).first();
        if (existing == null) {
            return false;
        }
        String owner = existing.getString("uuid");
        if (!uniqueId.toString().equals(owner) && this.api.network().isOnline(UUID.fromString(owner))) {
            return false;
        }
        // only replaced if the old owner is still the same - two servers cannot both take it over
        return this.mongoDB.collection(MongoDBCollection.NICKS)
                .replaceOne(Filters.and(MongoDB.byId(id), Filters.eq("uuid", owner)), document, new ReplaceOptions())
                .getModifiedCount() == 1;
    }

    /** Frees all nicknames of a player */
    public void release(UUID uniqueId) {
        this.mongoDB.collection(MongoDBCollection.NICKS).deleteMany(Filters.eq("uuid", uniqueId.toString()));
    }

    /** @return {@code true} if a real player with this name has been on the network */
    public boolean isKnownPlayer(String name) {
        return this.api.network().getUniqueId(name) != null;
    }

    // ---------------------------------------------------------------- skins

    /** @return a random skin of the pool, {@code null} if the pool is empty */
    public @Nullable NickSkin randomSkin() {
        Document document = this.mongoDB.collection(MongoDBCollection.NICK_SKINS)
                .aggregate(List.of(Aggregates.sample(1))).first();
        return document != null ? new NickSkin(document.getString("texture"), document.getString("signature")) : null;
    }

    /**
     * Adds a skin to the pool.
     *
     * @return {@code false} if the skin is already in the pool
     */
    public boolean addSkin(NickSkin skin, String addedBy) {
        Document document = new Document("_id", hash(skin.texture()))
                .append("texture", skin.texture())
                .append("signature", skin.signature())
                .append("addedBy", addedBy)
                .append("addedAt", System.currentTimeMillis());
        return this.mongoDB.insert(document, MongoDBCollection.NICK_SKINS);
    }

    public long countSkins() {
        return this.mongoDB.collection(MongoDBCollection.NICK_SKINS).countDocuments();
    }

    /** Empties the skin pool */
    public long clearSkins() {
        return this.mongoDB.collection(MongoDBCollection.NICK_SKINS).deleteMany(new Document()).getDeletedCount();
    }

    // the same texture always gets the same id, so a skin is never added twice
    private static String hash(String texture) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(texture.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
