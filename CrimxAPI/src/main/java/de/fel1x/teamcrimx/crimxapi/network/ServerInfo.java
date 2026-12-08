package de.fel1x.teamcrimx.crimxapi.network;

import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;

/**
 * Snapshot of a server of the network, independent of the cloud system.
 *
 * @param name          unique name, e.g. {@code MlgWars-2}
 * @param task          the task (template) the server was created from, e.g. {@code MlgWars}
 * @param taskServiceId number of the server within its task
 * @param lobby         the task of the server is a lobby (players log in there and return after a round)
 * @param online        the server is started, connected and accepts players
 * @param starting      the process is running but the server is not online yet
 * @param prepared      the server was created but its process was never started
 * @param inGame        the server reported that it is not joinable (round running, setup, ...)
 * @param motd          what the server published as description (map, size), empty if nothing
 * @param properties    custom values: the ones the server was requested with and the ones it published
 */
public record ServerInfo(String name, String task, int taskServiceId, Set<String> groups, boolean lobby, boolean online,
                         boolean starting, boolean prepared, boolean inGame, int onlineCount, int maxPlayers, String motd,
                         Map<String, Object> properties) {

    public int freeSlots() {
        return this.maxPlayers - this.onlineCount;
    }

    /** @return a published text value, {@code null} if missing */
    public @Nullable String stringProperty(String key) {
        Object value = this.properties.get(key);
        return value != null ? value.toString() : null;
    }

    public boolean hasProperty(String key) {
        return this.properties.containsKey(key);
    }

    public int intProperty(String key, int defaultValue) {
        return this.properties.get(key) instanceof Number number ? number.intValue() : defaultValue;
    }

    public boolean booleanProperty(String key, boolean defaultValue) {
        return this.properties.get(key) instanceof Boolean value ? value : defaultValue;
    }

    /**
     * @return {@code true} if the server belongs to the given task or group
     */
    public boolean belongsTo(String taskOrGroup) {
        return this.task.equalsIgnoreCase(taskOrGroup) || this.groups.stream().anyMatch(taskOrGroup::equalsIgnoreCase);
    }
}
