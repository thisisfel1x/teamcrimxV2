package de.fel1x.teamcrimx.crimxlobby.npc;

import de.dytanic.cloudnet.common.document.gson.JsonDocument;
import de.dytanic.cloudnet.driver.CloudNetDriver;
import de.dytanic.cloudnet.driver.service.ServiceConfiguration;
import de.dytanic.cloudnet.driver.service.ServiceInfoSnapshot;
import de.dytanic.cloudnet.driver.service.ServiceLifeCycle;
import de.dytanic.cloudnet.driver.service.ServiceTask;
import de.dytanic.cloudnet.ext.bridge.BridgeServiceProperty;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.util.ServiceCache;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Quick join for MlgWars: sends a player to a joinable server of the wanted mode or starts one.
 * <p>
 * Rules which keep the cloud from being flooded with servers:
 * <ul>
 *     <li>a joinable server is always preferred over a new one</li>
 *     <li>while a server of a mode is starting, nobody can start another one - players are
 *     put into a waiting list instead and get connected as soon as the server is in its lobby phase</li>
 *     <li>requests of one player are rate limited</li>
 * </ul>
 * All CloudNet requests run off the main thread.
 */
public final class MlgWarsQuickJoin {

    public enum Mode {
        SOLO("Solo"), TEAM("Team");

        private final String displayName;

        Mode(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return this.displayName;
        }
    }

    private static final Component PREFIX = Prefix.of("Cloud", NamedTextColor.AQUA);
    private static final long REQUEST_COOLDOWN_MILLIS = 3_000L;

    private final CrimxLobby plugin;
    private final ServiceCache serviceCache;
    private final String taskName;
    private final long startTimeoutMillis;

    /** waiting players per mode: player -> time of the request */
    private final Map<Mode, Map<UUID, Long>> waiting = new EnumMap<>(Mode.class);
    /** time when this lobby last started a server of a mode */
    private final Map<Mode, Long> lastStart = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastRequest = new ConcurrentHashMap<>();

    public MlgWarsQuickJoin(CrimxLobby plugin) {
        this.plugin = plugin;
        this.serviceCache = plugin.getServiceCache();
        this.taskName = plugin.getConfig().getString("mlgwars.task", "MlgWars");
        this.startTimeoutMillis = plugin.getConfig().getLong("mlgwars.start-timeout", 120) * 1000L;

        for (Mode mode : Mode.values()) {
            this.waiting.put(mode, new LinkedHashMap<>());
        }
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::processWaiting, 40L, 40L);
    }

    /**
     * Handles a quick join request of a player (call from the main thread).
     */
    public void request(Player player, Mode mode) {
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

        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> this.handleRequest(player, mode));
    }

    public void handleQuit(Player player) {
        this.lastRequest.remove(player.getUniqueId());
        synchronized (this.waiting) {
            this.waiting.values().forEach(queue -> queue.remove(player.getUniqueId()));
        }
    }

    // ---------------------------------------------------------------- async part

    private void handleRequest(Player player, Mode mode) {
        List<ServiceInfoSnapshot> services = this.fetchServices();

        ServiceInfoSnapshot joinable = this.findJoinable(services, mode, 1);
        if (joinable != null) {
            player.sendMessage(Messages.info(PREFIX, "Du wirst mit ", Messages.hl(joinable.getName()), " verbunden"));
            CrimxAPI.get().network().connect(player.getUniqueId(), joinable.getName());
            return;
        }

        synchronized (this.waiting) {
            this.waiting.get(mode).put(player.getUniqueId(), System.currentTimeMillis());
        }

        if (this.isStarting(services, mode)) {
            player.sendMessage(Messages.info(PREFIX, "Ein ", Messages.hl(mode.getDisplayName() + "-Server"),
                    " startet bereits. Du wirst automatisch verbunden"));
            return;
        }

        if (this.startService(services, mode)) {
            player.sendMessage(Messages.info(PREFIX, "Ein ", Messages.hl(mode.getDisplayName() + "-Server"),
                    " wird gestartet. Du wirst automatisch verbunden"));
        } else {
            synchronized (this.waiting) {
                this.waiting.get(mode).remove(player.getUniqueId());
            }
            player.sendMessage(Messages.error(PREFIX, "Es konnte kein Server gestartet werden. Versuche es später erneut"));
        }
    }

    // runs every two seconds: connects waiting players as soon as a server of their mode is joinable
    private void processWaiting() {
        boolean anybodyWaiting;
        synchronized (this.waiting) {
            anybodyWaiting = this.waiting.values().stream().anyMatch(queue -> !queue.isEmpty());
        }
        if (!anybodyWaiting) {
            return;
        }

        List<ServiceInfoSnapshot> services = this.fetchServices();
        long now = System.currentTimeMillis();

        for (Mode mode : Mode.values()) {
            List<UUID> toConnect = new ArrayList<>();
            List<UUID> timedOut = new ArrayList<>();
            ServiceInfoSnapshot target;

            synchronized (this.waiting) {
                Map<UUID, Long> queue = this.waiting.get(mode);
                if (queue.isEmpty()) {
                    continue;
                }

                target = this.findJoinable(services, mode, 1);
                int freeSlots = target != null ? freeSlots(target) : 0;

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
                        Messages.hl(target.getName()), " ist bereit"));
                CrimxAPI.get().network().connect(uniqueId, target.getName());
            }
            for (UUID uniqueId : timedOut) {
                CrimxAPI.get().network().sendMessage(uniqueId, Messages.error(PREFIX,
                        "Der Server konnte nicht rechtzeitig gestartet werden. Versuche es erneut"));
            }
        }
    }

    private List<ServiceInfoSnapshot> fetchServices() {
        return this.serviceCache.refresh().stream()
                .filter(service -> service.getServiceId().getTaskName().equalsIgnoreCase(this.taskName))
                .toList();
    }

    /**
     * @return the fullest server of the mode which is in its lobby phase and has room, or {@code null}
     */
    private @Nullable ServiceInfoSnapshot findJoinable(List<ServiceInfoSnapshot> services, Mode mode, int neededSlots) {
        return services.stream()
                .filter(ServiceCache::isOnline)
                .filter(service -> modeOf(service) == mode)
                .filter(service -> !service.getProperty(BridgeServiceProperty.IS_IN_GAME).orElse(true))
                .filter(service -> freeSlots(service) >= neededSlots)
                .max(Comparator.comparingInt(service -> service.getProperty(BridgeServiceProperty.ONLINE_COUNT).orElse(0)))
                .orElse(null);
    }

    /**
     * @return {@code true} if a server of the mode was requested recently or is booting right now
     */
    private boolean isStarting(List<ServiceInfoSnapshot> services, Mode mode) {
        Long started = this.lastStart.get(mode);
        if (started != null && System.currentTimeMillis() - started < this.startTimeoutMillis) {
            return true;
        }
        return services.stream().anyMatch(service -> modeOf(service) == mode && !ServiceCache.isOnline(service)
                && service.getLifeCycle() == ServiceLifeCycle.RUNNING);
    }

    private boolean startService(List<ServiceInfoSnapshot> services, Mode mode) {
        // a prepared service of the mode which was never started is used before a new one is created
        ServiceInfoSnapshot prepared = services.stream()
                .filter(service -> modeOf(service) == mode && service.getLifeCycle() == ServiceLifeCycle.PREPARED)
                .findFirst().orElse(null);
        if (prepared != null) {
            this.lastStart.put(mode, System.currentTimeMillis());
            prepared.provider().start();
            return true;
        }

        ServiceTask task = CloudNetDriver.getInstance().getServiceTaskProvider().getServiceTask(this.taskName);
        if (task == null) {
            this.plugin.getLogger().warning("CloudNet task '" + this.taskName + "' does not exist");
            return false;
        }

        // MlgWars reads this property on startup and only picks maps of the requested mode
        ServiceInfoSnapshot service = ServiceConfiguration.builder()
                .task(task)
                .properties(new JsonDocument("team", mode == Mode.TEAM))
                .build().createNewService();
        if (service == null) {
            return false;
        }

        this.lastStart.put(mode, System.currentTimeMillis());
        service.provider().start();
        return true;
    }

    private boolean isWaiting(UUID uniqueId) {
        synchronized (this.waiting) {
            return this.waiting.values().stream().anyMatch(queue -> queue.containsKey(uniqueId));
        }
    }

    private static int freeSlots(ServiceInfoSnapshot service) {
        return service.getProperty(BridgeServiceProperty.MAX_PLAYERS).orElse(0)
                - service.getProperty(BridgeServiceProperty.ONLINE_COUNT).orElse(0);
    }

    /**
     * A running server publishes its real team size ("teamSize"); a server which is still
     * booting is only known by the mode it was requested with ("team").
     */
    private static @Nullable Mode modeOf(ServiceInfoSnapshot service) {
        if (service.getProperties().contains("teamSize")) {
            return service.getProperties().getInt("teamSize") > 1 ? Mode.TEAM : Mode.SOLO;
        }
        JsonDocument requested = service.getConfiguration().getProperties();
        if (requested != null && requested.contains("team")) {
            return requested.getBoolean("team") ? Mode.TEAM : Mode.SOLO;
        }
        return null;
    }
}
