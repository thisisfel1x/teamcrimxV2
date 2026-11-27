package de.fel1x.teamcrimx.mlgwars.maphandler;

import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.mlgwars.objects.GameMap;
import org.bson.Document;

import java.util.ArrayList;
import java.util.List;

/**
 * Map configurations in the {@code mlgwars_maps} collection. All methods block.
 */
public final class MapRepository {

    private final MongoDB mongoDB = CrimxAPI.get().getMongoDB();

    public List<GameMap> findAll() {
        List<GameMap> maps = new ArrayList<>();
        for (Document document : this.mongoDB.collection(MongoDBCollection.MLGWARS_MAPS).find()) {
            GameMap map = GameMap.fromDocument(document);
            if (map != null) {
                maps.add(map);
            }
        }
        return maps;
    }

    public void save(GameMap map) {
        this.mongoDB.collection(MongoDBCollection.MLGWARS_MAPS).replaceOne(MongoDB.byId(map.name()), map.toDocument(),
                new ReplaceOptions().upsert(true));
    }

    public void setPosition(String map, String key, Position position) {
        this.mongoDB.collection(MongoDBCollection.MLGWARS_MAPS).updateOne(MongoDB.byId(map),
                Updates.set("positions." + key, position.toDocument()));
    }

    public void setBuilder(String map, String builder) {
        this.mongoDB.collection(MongoDBCollection.MLGWARS_MAPS).updateOne(MongoDB.byId(map), Updates.set("builder", builder));
    }
}
