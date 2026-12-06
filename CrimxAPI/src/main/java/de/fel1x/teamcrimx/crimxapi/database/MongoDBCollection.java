package de.fel1x.teamcrimx.crimxapi.database;

public enum MongoDBCollection {

    USERS("users"),
    LOBBY("lobby"),
    MLGWARS("mlgwars"),
    MLGWARS_TOURNAMENT("mlgwars_tournament"),
    CAPTURE_THE_FLAG("capturetheflag"),
    BINGO("bingo"),
    BEDWARS("bedwars"),
    FORCE_ITEM_BATTLE("forceitembattle"),
    KEKSTURM("keksturm"),
    /** Map configurations of MlgWars (size, positions); the worlds themselves live in GridFS */
    MLGWARS_MAPS("mlgwars_maps"),
    /** Map configurations of BedWars (spawns, beds, spawners); the worlds themselves live in GridFS */
    BEDWARS_ARENAS("bedwars_arenas"),
    /** Map configurations of Keksturm (spawns, NPCs, towers, machine areas); the worlds themselves live in GridFS */
    KEKSTURM_ARENAS("keksturm_arenas"),
    /** Structures of the Keksturm machines (NBT), saved on the setup server */
    KEKSTURM_MACHINES("keksturm_machines"),
    FLOOR_IS_LAVA("floorislava"),
    SUGGESTIONS("suggestions"),
    BUGS("bugs"),
    CLAN("clan"),
    FRIENDS("friends"),
    PARTIES("parties"),
    COSMETIC("cosmetics"),
    STATISTICS("statistics"),
    /** Nicknames in use, one document per name */
    NICKS("nicks"),
    /** Skins nicked players can get */
    NICK_SKINS("nick_skins"),
    /** Players waiting for a game, one document per player */
    QUEUE("queue"),
    /** Matches of all game servers, one document per match */
    MATCHES("matches"),
    /** Where a player has to go when they arrive on a game server, one document per player */
    MATCH_ASSIGNMENTS("match_assignments"),
    /** Network wide counters (match numbers) */
    COUNTERS("counters"),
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
