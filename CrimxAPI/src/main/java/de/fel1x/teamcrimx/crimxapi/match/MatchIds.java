package de.fel1x.teamcrimx.crimxapi.match;

import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import org.bson.Document;

/**
 * Network wide names of matches: {@code <Task>-<n>}, counted per task in {@code counters}.
 * Blocks.
 */
public final class MatchIds {

    /** numbers wrap so that names stay short; 999 rounds of one task never run at the same time */
    private static final int WRAP = 999;

    private final MongoDB mongoDB;

    public MatchIds(CrimxAPI api) {
        this.mongoDB = api.getMongoDB();
    }

    /** @return a new match name, e.g. {@code BedWars-12} */
    public String next(String task) {
        Document counter = this.mongoDB.collection(MongoDBCollection.COUNTERS).findOneAndUpdate(
                MongoDB.byId("match:" + task), Updates.inc("n", 1),
                new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER));
        long n = counter != null && counter.get("n") instanceof Number number ? number.longValue() : 1L;
        return task + "-" + ((n - 1) % WRAP + 1);
    }
}
