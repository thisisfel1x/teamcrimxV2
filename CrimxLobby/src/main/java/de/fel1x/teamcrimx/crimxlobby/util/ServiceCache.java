package de.fel1x.teamcrimx.crimxlobby.util;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.List;

/**
 * Snapshot of all servers of the network, refreshed off the main thread every two seconds.
 * <p>
 * Asking the cloud for servers is a blocking network request. Inventories and scoreboards read
 * from this cache instead, so nothing on the main thread ever waits for the cloud.
 */
public final class ServiceCache {

    private static final long REFRESH_TICKS = 40L;

    private volatile List<ServerInfo> servers = List.of();

    public ServiceCache(Plugin plugin) {
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::refresh, 0L, REFRESH_TICKS);
    }

    /**
     * Fetches the servers right now (blocking - not for the main thread).
     */
    public List<ServerInfo> refresh() {
        this.servers = List.copyOf(CrimxAPI.get().network().getServers());
        return this.servers;
    }

    public List<ServerInfo> getServers() {
        return this.servers;
    }

    public List<ServerInfo> getServersByTask(String taskName) {
        return this.servers.stream().filter(server -> server.task().equalsIgnoreCase(taskName)).toList();
    }

    /**
     * @return players on all online servers which belong to one of the given tasks or groups
     */
    public int getOnlineCount(String... tasksOrGroups) {
        int count = 0;
        for (ServerInfo server : this.servers) {
            if (!server.online()) {
                continue;
            }
            for (String name : tasksOrGroups) {
                if (server.belongsTo(name)) {
                    count += server.onlineCount();
                    break;
                }
            }
        }
        return count;
    }
}
