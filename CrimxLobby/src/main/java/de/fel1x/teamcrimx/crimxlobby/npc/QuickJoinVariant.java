package de.fel1x.teamcrimx.crimxlobby.npc;

import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;

import java.util.Map;
import java.util.function.Predicate;

/**
 * One option of the quick join, e.g. "MlgWars Team" or "Bingo 4x2".
 *
 * @param id              unique id within the lobby
 * @param task            CrimxCloud task of the game servers
 * @param displayName     shown in messages ("Bingo 4x2")
 * @param startProperties handed to a newly started server, which configures itself accordingly
 * @param matches         recognises servers of this variant - running ones by what they published,
 *                        booting ones by the start properties they were requested with
 */
public record QuickJoinVariant(String id, String task, String displayName, Map<String, Object> startProperties,
                               Predicate<ServerInfo> matches) {

    /**
     * A variant whose servers are recognised by one property, e.g. {@code size = "4x2"}.
     */
    public static QuickJoinVariant byProperty(String id, String task, String displayName, String key, Object value) {
        return new QuickJoinVariant(id, task, displayName, Map.of(key, value),
                server -> server.task().equalsIgnoreCase(task) && value.equals(server.properties().get(key)));
    }
}
