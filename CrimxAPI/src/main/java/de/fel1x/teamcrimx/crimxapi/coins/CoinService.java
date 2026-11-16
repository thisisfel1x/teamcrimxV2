package de.fel1x.teamcrimx.crimxapi.coins;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import org.bson.Document;
import org.bson.conversions.Bson;

import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The network currency. Balances live in the {@code coins} field of the user document.
 * <p>
 * Every change is a single atomic database operation ({@code $inc} / conditional update), so
 * parallel changes from different servers or threads can neither get lost nor push a balance
 * below zero. All methods block.
 */
public final class CoinService {

    private static final String FIELD = "coins";

    private final MongoDB mongoDB;
    private final List<CoinChangeListener> listeners = new CopyOnWriteArrayList<>();

    public CoinService(CrimxAPI api) {
        this.mongoDB = api.getMongoDB();
    }

    public void addListener(CoinChangeListener listener) {
        this.listeners.add(listener);
    }

    public void removeListener(CoinChangeListener listener) {
        this.listeners.remove(listener);
    }

    /**
     * @return the current balance, {@code 0} for unknown players
     */
    public int get(UUID uniqueId) {
        return balance(this.mongoDB.getDocument(uniqueId, MongoDBCollection.USERS));
    }

    /**
     * Adds coins to the balance.
     *
     * @param amount must not be negative
     * @return the new balance, empty if the player is unknown
     */
    public OptionalInt add(UUID uniqueId, int amount) {
        requireNotNegative(amount);
        return this.apply(MongoDB.byId(uniqueId), Updates.inc(FIELD, amount), uniqueId);
    }

    /**
     * Removes coins if - and only if - the player can afford it.
     *
     * @param amount must not be negative
     * @return the new balance, empty if the balance is too low or the player is unknown
     */
    public OptionalInt remove(UUID uniqueId, int amount) {
        requireNotNegative(amount);
        return this.apply(Filters.and(MongoDB.byId(uniqueId), Filters.gte(FIELD, amount)),
                Updates.inc(FIELD, -amount), uniqueId);
    }

    /**
     * Removes up to {@code amount} coins, the balance never drops below zero.
     *
     * @return the new balance, empty if the player is unknown
     */
    public OptionalInt removeUpTo(UUID uniqueId, int amount) {
        requireNotNegative(amount);
        OptionalInt result = this.remove(uniqueId, amount);
        return result.isPresent() ? result : this.set(uniqueId, 0);
    }

    /**
     * @return the new balance, empty if the player is unknown
     */
    public OptionalInt set(UUID uniqueId, int amount) {
        requireNotNegative(amount);
        return this.apply(MongoDB.byId(uniqueId), Updates.set(FIELD, amount), uniqueId);
    }

    public boolean has(UUID uniqueId, int amount) {
        return this.get(uniqueId) >= amount;
    }

    private OptionalInt apply(Bson filter, Bson update, UUID uniqueId) {
        Document updated = this.mongoDB.findAndUpdate(filter, MongoDBCollection.USERS, update);
        if (updated == null) {
            return OptionalInt.empty();
        }

        int newBalance = balance(updated);
        for (CoinChangeListener listener : this.listeners) {
            listener.onCoinsChange(uniqueId, newBalance);
        }
        return OptionalInt.of(newBalance);
    }

    private static int balance(Document document) {
        return document != null && document.get(FIELD) instanceof Number number ? number.intValue() : 0;
    }

    private static void requireNotNegative(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("amount must not be negative: " + amount);
        }
    }
}
