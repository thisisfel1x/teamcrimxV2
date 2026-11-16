package de.fel1x.teamcrimx.crimxapi.user;

import org.bson.Document;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Snapshot of a player's document in the {@code users} collection.
 */
public record NetworkUser(UUID uniqueId, String name, int coins, long firstJoin, long lastJoin, long onlineTime,
                          long lastJoinMe, @Nullable UUID currentClan, String skinTexture, String skinSignature) {

    public static NetworkUser fromDocument(Document document) {
        String clan = document.getString("currentClan");
        return new NetworkUser(
                UUID.fromString(document.getString("_id")),
                document.get("name", "Unbekannt"),
                number(document, "coins").intValue(),
                number(document, "firstJoin").longValue(),
                number(document, "lastJoin").longValue(),
                number(document, "onlinetime").longValue(),
                number(document, "lastJoinMe").longValue(),
                clan != null ? UUID.fromString(clan) : null,
                document.get("skinTexture", ""),
                document.get("skinSignature", ""));
    }

    private static Number number(Document document, String key) {
        return document.get(key) instanceof Number number ? number : 0;
    }
}
