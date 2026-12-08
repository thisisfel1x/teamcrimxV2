package de.fel1x.teamcrimx.crimxlobby.npc;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.match.MatchRole;
import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.util.ServiceCache;
import de.fel1x.teamcrimx.crimxpaper.game.TestRound;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Test rounds for admins from the game menu: a new round of the variant only for the admin, which
 * starts as soon as they are there ({@link TestRound}). Match servers get a new match on a server
 * with free match slots; without one, and for games with one round per server, a new server is
 * started and the admin is sent once it is ready.
 */
public final class TestRoundService {

    private static final long POLL_TICKS = 20L;

    private final CrimxLobby plugin;
    private final long timeoutMillis;
    private final Set<UUID> preparing = ConcurrentHashMap.newKeySet();

    public TestRoundService(CrimxLobby plugin) {
        this.plugin = plugin;
        this.timeoutMillis = plugin.getConfig().getLong("quickjoin.start-timeout", 120) * 1000L;
    }

    /** @return the game of a variant ({@code bedwars-4x1} - {@code bedwars}), the prefix of its permissions */
    public static String game(QuickJoinVariant variant) {
        int dash = variant.id().indexOf('-');
        return dash > 0 ? variant.id().substring(0, dash) : variant.id();
    }

    /** @return {@code true} if the player may start test rounds of the variant */
    public static boolean mayStart(Player player, QuickJoinVariant variant) {
        return player.hasPermission(TestRound.permission(game(variant)));
    }

    public void start(Player player, QuickJoinVariant variant) {
        if (!mayStart(player, variant)) {
            player.sendMessage(Messages.error(QuickJoinService.PREFIX, "Du darfst keine Testrunden starten"));
            return;
        }
        UUID uniqueId = player.getUniqueId();
        if (!this.preparing.add(uniqueId)) {
            player.sendMessage(Messages.error(QuickJoinService.PREFIX, "Deine Testrunde wird bereits vorbereitet"));
            return;
        }
        // a test round replaces a place in the queue
        this.plugin.getQuickJoin().leaveSilently(player);
        player.sendMessage(Messages.info(QuickJoinService.PREFIX, "Eine Testrunde ", Messages.hl(variant.displayName()), " wird vorbereitet"));

        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            CrimxAPI api = CrimxAPI.get();
            ServerInfo host = this.matchHost(api.network().getServers(), variant);
            if (host != null) {
                this.sendIntoNewMatch(api, uniqueId, host.name(), variant);
                return;
            }
            String server = api.network().startServer(variant.task(), properties(variant));
            if (server == null) {
                this.preparing.remove(uniqueId);
                this.plugin.getLogger().warning("Could not start a test server of task '" + variant.task() + "'");
                api.network().sendMessage(uniqueId, Messages.error(QuickJoinService.PREFIX, "Der Server konnte nicht gestartet werden"));
                return;
            }
            this.plugin.getLogger().info("Started " + server + " for a test round of " + variant.id());
            this.waitFor(uniqueId, server, variant, System.currentTimeMillis());
        });
    }

    // the variant's properties plus "test": the game starts the round with the first player
    private static Map<String, Object> properties(QuickJoinVariant variant) {
        Map<String, Object> properties = new HashMap<>(variant.startProperties());
        properties.put(TestRound.PROPERTY, true);
        return properties;
    }

    // a running match server of the task with free match slots, the emptiest first
    private @Nullable ServerInfo matchHost(List<ServerInfo> servers, QuickJoinVariant variant) {
        return servers.stream()
                .filter(server -> server.task().equalsIgnoreCase(variant.task()) && ServiceCache.isMatchServer(server)
                        && server.online() && QuickJoinService.isGameServer(server) && server.intProperty("match-capacity", 0) > 0)
                .max(Comparator.comparingInt(server -> server.intProperty("match-capacity", 0)))
                .orElse(null);
    }

    private void sendIntoNewMatch(CrimxAPI api, UUID uniqueId, String server, QuickJoinVariant variant) {
        this.preparing.remove(uniqueId);
        String matchId = api.matchIds().next(variant.task());
        api.network().sendMessage(uniqueId, Messages.info(QuickJoinService.PREFIX, "Du wirst mit deiner Testrunde ",
                Messages.hl(matchId), " verbunden"));
        api.matchRouter().sendTo(List.of(uniqueId), server, matchId, MatchRole.PLAY, variant.id(), properties(variant));
    }

    private void waitFor(UUID uniqueId, String server, QuickJoinVariant variant, long started) {
        BukkitTask[] task = new BukkitTask[1];
        task[0] = Bukkit.getScheduler().runTaskTimerAsynchronously(this.plugin, () -> {
            CrimxAPI api = CrimxAPI.get();
            if (!api.network().isOnline(uniqueId)) {
                this.preparing.remove(uniqueId);
                task[0].cancel();
                return;
            }
            ServerInfo info = api.network().getServers().stream()
                    .filter(candidate -> candidate.name().equals(server)).findFirst().orElse(null);
            if (info != null && info.online()) {
                if (ServiceCache.isMatchServer(info)) {
                    // the server publishes its match slots right after starting
                    if (info.intProperty("match-capacity", 0) > 0) {
                        task[0].cancel();
                        this.sendIntoNewMatch(api, uniqueId, server, variant);
                        return;
                    }
                } else if (!info.inGame()) {
                    // one round per server: the server itself is the test round
                    this.preparing.remove(uniqueId);
                    task[0].cancel();
                    api.network().sendMessage(uniqueId, Messages.info(QuickJoinService.PREFIX, "Du wirst mit deiner Testrunde ",
                            Messages.hl(server), " verbunden"));
                    api.network().connect(uniqueId, server);
                    return;
                }
            }
            if (System.currentTimeMillis() - started > this.timeoutMillis) {
                this.preparing.remove(uniqueId);
                task[0].cancel();
                api.network().sendMessage(uniqueId, Messages.error(QuickJoinService.PREFIX, "Der Server ", Messages.hl(server),
                        " ist nicht rechtzeitig gestartet"));
            }
        }, POLL_TICKS, POLL_TICKS);
    }
}
