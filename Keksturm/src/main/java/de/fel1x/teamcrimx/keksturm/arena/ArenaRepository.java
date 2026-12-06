package de.fel1x.teamcrimx.keksturm.arena;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import org.bson.Document;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Map configurations in the {@code keksturm_arenas} collection. All methods block.
 */
public final class ArenaRepository {

    private final MongoDB mongoDB = CrimxAPI.get().getMongoDB();

    public @Nullable ArenaConfig find(String name) {
        Document document = this.mongoDB.collection(MongoDBCollection.KEKSTURM_ARENAS)
                .find(Filters.regex("_id", "^" + Pattern.quote(name) + "$", "i")).first();
        return document != null ? ArenaConfig.fromDocument(document) : null;
    }

    /**
     * @return all complete maps of a variant ("enabled" is set when the setup was saved without errors)
     */
    public List<ArenaConfig> findPlayable(Variant variant) {
        List<ArenaConfig> arenas = new ArrayList<>();
        for (Document document : this.mongoDB.collection(MongoDBCollection.KEKSTURM_ARENAS)
                .find(Filters.and(Filters.eq("variant", variant.getName()), Filters.eq("enabled", true)))) {
            ArenaConfig config = ArenaConfig.fromDocument(document);
            if (config != null) {
                arenas.add(config);
            }
        }
        return arenas;
    }

    public List<String> listNames() {
        List<String> names = new ArrayList<>();
        for (Document document : this.mongoDB.collection(MongoDBCollection.KEKSTURM_ARENAS).find()) {
            names.add(document.getString("_id") + " (" + document.getString("variant")
                    + (document.getBoolean("enabled", false) ? "" : ", unvollständig") + ")");
        }
        return names;
    }

    /**
     * @param enabled whether game servers may pick the map
     */
    public void save(ArenaConfig config, boolean enabled) {
        this.mongoDB.collection(MongoDBCollection.KEKSTURM_ARENAS).replaceOne(MongoDB.byId(config.getName()),
                config.toDocument().append("enabled", enabled), new ReplaceOptions().upsert(true));
    }
}
