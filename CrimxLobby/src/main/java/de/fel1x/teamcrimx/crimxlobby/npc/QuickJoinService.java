package de.fel1x.teamcrimx.crimxlobby.npc;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.util.ServiceCache;
import de.fel1x.teamcrimx.crimxpaper.game.SetupMode;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Quick join: sends a player to a joinable server of the wanted {@link QuickJoinVariant} or starts one.
 * <p>
 * Rules which keep the cloud from being flooded with servers:
 * <ul>
 *     <li>a joinable server is always preferred over a new one</li>
 *     <li>while a server of a variant is starting, nobody can start another one - players are
 *     put into a waiting list instead and get connected as soon as the server is in its lobby phase</li>
 *     <li>requests of one player are rate limited</li>
 * </ul>
 * All cloud requests run off the main thread.
 */
public final class QuickJoinService {

    public static final Component PREFIX = Prefix.of("Cloud", NamedTextColor.AQUA);
    private static final long REQUEST_COOLDOWN_MILLIS = 3_000L;

    private final CrimxLobby plugin;
    private final ServiceCache serviceCache;
    private final long startTimeoutMillis;

    /** waiting players per variant: player -> time of the request */
    private final Map<QuickJoinVariant, Map<UUID, Long>> waiting = new LinkedHashMap<>();
    /** time when this lobby last started a server of a variant */
    private final Map<QuickJoinVariant, Long> lastStart = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastRequest = new ConcurrentHashMap<>();

    public QuickJoinService(CrimxLobby plugin) {
        this.plugin = plugin;
        this.serviceCache = plugin.getServiceCache();
        this.startTimeoutMillis = plugin.getConfig().getLong("quickjoin.start-timeout", 120) * 1000L;
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::processWaiting, 40L, 40L);
    }

    /**
     * Handles a quick join request of a player (call from the main thread).
     */
    public void request(Player player, QuickJoinVariant variant) {
        UUID uniqueId = player.getUniqueId();
        long now = System.currentTimeMillis();

        Long last = this.lastRequest.put(uniqueId, now);
        if (last != null && now - last < REQUEST_COOLDOWN_MILLIS) {
            player.sendMessage(Messages.error(PREFIX, "Bitte warte einen Moment"));
            return;
        }
        if (this.isWaiting(uniqueId)) {
            player.sendMessage(Messages.info(PREFIX, "Du wirst verbunden, sobald dein Server bereit ist"));
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> this.handleRequest(player, variant));
    }

    public void handleQuit(Player player) {
        this.lastRequest.remove(player.getUniqueId());
        synchronized (this.waiting) {
            this.waiting.values().forEach(queue -> queue.remove(player.getUniqueId()));
        }
    }

    // ---------------------------------------------------------------- async part

    private void handleRequest(Player player, QuickJoinVariant variant) {
        List<ServerInfo> services = this.fetchServices(variant);

        ServerInfo joinable = this.findJoinable(services, variant);
        if (joinable != null) {
            player.sendMessage(Messages.info(PREFIX, "Du wirst mit ", Messages.hl(joinable.name()), " verbunden"));
            CrimxAPI.get().network().connect(player.getUniqueId(), joinable.name());
            return;
        }

        synchronized (this.waiting) {
            this.waiting.computeIfAbsent(variant, key -> new LinkedHashMap<>()).put(player.getUniqueId(), System.currentTimeMillis());
        }

        if (this.isStarting(services, variant)) {
            player.sendMessage(Messages.info(PREFIX, "Ein ", Messages.hl(variant.displayName() + "-Server"),
                    " startet bereits. Du wirst automatisch verbunden"));
            return;
        }

        if (this.startService(services, variant)) {
            player.sendMessage(Messages.info(PREFIX, "Ein ", Messages.hl(variant.displayName() + "-Server"),
                    " wird gestartet. Du wirst automatisch verbunden"));
        } else {
            synchronized (this.waiting) {
                this.waiting.get(variant).remove(player.getUniqueId());
            }
            player.sendMessage(Messages.error(PREFIX, "Es konnte kein Server gestartet werden. Versuche es später erneut"));
        }
    }

    // runs every two seconds: connects waiting players as soon as a server of their variant is joinable
    private void processWaiting() {
        List<QuickJoinVariant> variants;
        synchronized (this.waiting) {
            variants = this.waiting.entrySet().stream().filter(entry -> !entry.getValue().isEmpty())
                    .map(Map.Entry::getKey).toList();
        }
        if (variants.isEmpty()) {
            return;
        }

        List<ServerInfo> all = this.serviceCache.refresh();
        long now = System.currentTimeMillis();

        for (QuickJoinVariant variant : variants) {
            List<UUID> toConnect = new ArrayList<>();
            List<UUID> timedOut = new ArrayList<>();
            ServerInfo target;

            synchronized (this.waiting) {
                Map<UUID, Long> queue = this.waiting.get(variant);
                target = this.findJoinable(all.stream().filter(variant.matches()).filter(QuickJoinService::isGameServer).toList(), variant);
                int freeSlots = target != null ? target.freeSlots() : 0;

                Iterator<Map.Entry<UUID, Long>> iterator = queue.entrySet().iterator();
                while (iterator.hasNext()) {
                    Map.Entry<UUID, Long> entry = iterator.next();
                    if (toConnect.size() < freeSlots) {
                        toConnect.add(entry.getKey());
                        iterator.remove();
                    } else if (now - entry.getValue() > this.startTimeoutMillis) {
                        timedOut.add(entry.getKey());
                        iterator.remove();
                    }
                }
            }

            for (UUID uniqueId : toConnect) {
                CrimxAPI.get().network().sendMessage(uniqueId, Messages.info(PREFIX, "Dein Server ",
                        Messages.hl(target.name()), " ist bereit"));
                CrimxAPI.get().network().connect(uniqueId, target.name());
            }
            for (UUID uniqueId : timedOut) {
                CrimxAPI.get().network().sendMessage(uniqueId, Messages.error(PREFIX,
                        "Der Server konnte nicht rechtzeitig gestartet werden. Versuche es erneut"));
            }
        }
    }

    private List<ServerInfo> fetchServices(QuickJoinVariant variant) {
        return this.serviceCache.refresh().stream().filter(variant.matches()).filter(QuickJoinService::isGameServer).toList();
    }

    // servers an admin started for setting up never take part in the quick join
    private static boolean isGameServer(ServerInfo service) {
        return !service.booleanProperty(SetupMode.PROPERTY, false);
    }

    /**
     * @return the fullest server of the variant which is in its lobby phase and has room, or {@code null}
     */
    private @Nullable ServerInfo findJoinable(List<ServerInfo> services, QuickJoinVariant variant) {
        return services.stream()
                .filter(service -> service.online() && !service.inGame() && service.freeSlots() > 0)
                .max(Comparator.comparingInt(ServerInfo::onlineCount))
                .orElse(null);
    }

    /**
     * @return {@code true} if a server of the variant was requested recently or is booting right now
     */
    private boolean isStarting(List<ServerInfo> services, QuickJoinVariant variant) {
        Long started = this.lastStart.get(variant);
        if (started != null && System.currentTimeMillis() - started < this.startTimeoutMillis) {
            return true;
        }
        return services.stream().anyMatch(ServerInfo::starting);
    }

    private boolean startService(List<ServerInfo> services, QuickJoinVariant variant) {
        // a prepared service of the variant which was never started is used before a new one is created
        ServerInfo prepared = services.stream().filter(ServerInfo::prepared).findFirst().orElse(null);
        if (prepared != null) {
            this.lastStart.put(variant, System.currentTimeMillis());
            CrimxAPI.get().network().startPreparedServer(prepared.name());
            return true;
        }

        if (CrimxAPI.get().network().startServer(variant.task(), variant.startProperties()) == null) {
            this.plugin.getLogger().warning("Could not start a server of task '" + variant.task() + "'");
            return false;
        }
        this.lastStart.put(variant, System.currentTimeMillis());
        return true;
    }

    private boolean isWaiting(UUID uniqueId) {
        synchronized (this.waiting) {
            return this.waiting.values().stream().anyMatch(queue -> queue.containsKey(uniqueId));
        }
    }
}
