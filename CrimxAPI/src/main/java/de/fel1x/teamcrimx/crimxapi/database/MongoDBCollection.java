package de.fel1x.teamcrimx.crimxapi.database;

public enum MongoDBCollection {

    USERS("users"),
    LOBBY("lobby"),
    MLGWARS("mlgwars"),
    MLGWARS_TOURNAMENT("mlgwars_tournament"),
    CAPTURE_THE_FLAG("capturetheflag"),
    BINGO("bingo"),
    BEDWARS("bedwars"),
    /** Map configurations of MlgWars (size, positions); the worlds themselves live in GridFS */
    MLGWARS_MAPS("mlgwars_maps"),
    /** Map configurations of BedWars (spawns, beds, spawners); the worlds themselves live in GridFS */
    BEDWARS_ARENAS("bedwars_arenas"),
    FLOOR_IS_LAVA("floorislava"),
    SUGGESTIONS("suggestions"),
    BUGS("bugs"),
    CLAN("clan"),
    FRIENDS("friends"),
    PARTIES("parties"),
    COSMETIC("cosmetics"),
    STATISTICS("statistics"),
    /** Short lived markers used to make sure a network wide event is handled by one server only */
    CLAIMS("claims");

    private final String collectionName;

    MongoDBCollection(String name) {
        this.collectionName = name;
    }

    public String getCollectionName() {
        return this.collectionName;
    }
}
