package de.fel1x.teamcrimx.crimxlobby.util;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.match.MatchInfo;
import de.fel1x.teamcrimx.crimxlobby.npc.QuickJoinService;
import de.fel1x.teamcrimx.crimxlobby.npc.QuickJoinVariant;
import org.jetbrains.annotations.Nullable;
import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Snapshot of all servers of the network, refreshed off the main thread every two seconds.
 * <p>
 * Asking the cloud for servers is a blocking network request. Inventories and scoreboards read
 * from this cache instead, so nothing on the main thread ever waits for the cloud.
 */
public final class ServiceCache {

    private static final long REFRESH_TICKS = 40L;

    private volatile List<ServerInfo> servers = List.of();
    private volatile List<MatchInfo> matches = List.of();

    public ServiceCache(Plugin plugin) {
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::refresh, 0L, REFRESH_TICKS);
    }

    /**
     * Fetches the servers right now (blocking - not for the main thread).
     */
    public List<ServerInfo> refresh() {
        List<ServerInfo> servers = List.copyOf(CrimxAPI.get().network().getServers());
        Set<String> online = servers.stream().filter(ServerInfo::online).map(server -> server.name().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        // matches of a server that is gone are not shown, even before their entry expires
        this.matches = CrimxAPI.get().matches().all().stream()
                .filter(match -> online.contains(match.server().toLowerCase(Locale.ROOT))).toList();
        this.servers = servers;
        return servers;
    }

    /** @return all matches of the network (servers with matches only) */
    public List<MatchInfo> getMatches() {
        return this.matches;
    }

    /**
     * @return the rounds of a variant: matches of servers with matches, and servers without matches
     * as one round each (online or starting)
     */
    public List<MatchInfo> getMatches(QuickJoinVariant variant) {
        return matchesOf(variant, this.servers, this.matches);
    }

    /** @return the round with that name (match id or server name), {@code null} if unknown */
    public @Nullable MatchInfo findMatch(String id) {
        for (MatchInfo match : this.matches) {
            if (match.id().equalsIgnoreCase(id)) {
                return match;
            }
        }
        for (ServerInfo server : this.servers) {
            if (server.name().equalsIgnoreCase(id) && !isMatchServer(server)) {
                return MatchInfo.ofServer(server);
            }
        }
        return null;
    }

    public static List<MatchInfo> matchesOf(QuickJoinVariant variant, List<ServerInfo> servers, List<MatchInfo> matches) {
        List<MatchInfo> result = new ArrayList<>();
        for (MatchInfo match : matches) {
            if (match.task().equalsIgnoreCase(variant.task()) && match.variant().equals(variant.id())) {
                result.add(match);
            }
        }
        for (ServerInfo server : servers) {
            if (!isMatchServer(server) && variant.matches().test(server) && QuickJoinService.isGameServer(server)
                    && (server.online() || server.starting())) {
                result.add(MatchInfo.ofServer(server));
            }
        }
        return result;
    }

    /** @return {@code true} if the server runs several matches (they are published separately) */
    public static boolean isMatchServer(ServerInfo server) {
        return server.booleanProperty("matches", false);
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
