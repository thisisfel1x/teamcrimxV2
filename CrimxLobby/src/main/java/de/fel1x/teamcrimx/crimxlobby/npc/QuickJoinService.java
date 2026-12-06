package de.fel1x.teamcrimx.crimxlobby.npc;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.match.MatchInfo;
import de.fel1x.teamcrimx.crimxapi.match.MatchRole;
import de.fel1x.teamcrimx.crimxapi.match.MatchState;
import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;
import de.fel1x.teamcrimx.crimxapi.party.Party;
import de.fel1x.teamcrimx.crimxapi.queue.QueueEntry;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.player.LobbyPlayerManager;
import de.fel1x.teamcrimx.crimxlobby.util.ServiceCache;
import de.fel1x.teamcrimx.crimxpaper.game.SetupMode;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Quick join through a network wide queue ({@link de.fel1x.teamcrimx.crimxapi.queue.QueueService}).
 * <p>
 * Every lobby puts its own players into the queue and shows them their status. Every two seconds
 * each lobby tries to claim the handling of every variant somebody waits for; the lobby that wins
 * hands the free places of joinable servers to the waiting players of all lobbies, the longest
 * waiting first, and starts a server if players are left over and none is starting. So two lobbies
 * never start a server for the same players.
 * <p>
 * Servers that run several matches get new matches for the players left over before a new server is
 * started; players are sent into a match with an assignment ({@code MatchRouter}).
 * <p>
 * A party waits as a whole: only the leader joins the queue, with the size of the party, and the
 * members follow the leader into the round.
 */
public final class QuickJoinService {

    public static final Component PREFIX = Prefix.of("Cloud", NamedTextColor.AQUA);

    private static final long REQUEST_COOLDOWN_MILLIS = 3_000L;
    /** a little shorter than the interval, so the lobby handling a variant can renew its claim */
    private static final long HANDLING_CLAIM_MILLIS = 1_500L;
    private static final long INTERVAL_TICKS = 40L;
    /** sizes like 8x2 (teams x players) */
    private static final Pattern SIZE = Pattern.compile("(\\d+)x(\\d+)");
    /** slots of a new match whose variant has no size */
    private static final int DEFAULT_SLOTS = 8;

    private final CrimxLobby plugin;
    private final ServiceCache serviceCache;
    private final long startGraceMillis;
    private final long queueTimeoutMillis;

    /** players of this lobby in the queue */
    private final Map<UUID, Waiting> waiting = new ConcurrentHashMap<>();
    /** players waiting network wide per variant id, refreshed every two seconds */
    private volatile Map<String, Integer> counts = Map.of();
    private final Map<UUID, Long> lastRequest = new ConcurrentHashMap<>();

    private record Waiting(QuickJoinVariant variant, long since) {
    }

    public QuickJoinService(CrimxLobby plugin) {
        this.plugin = plugin;
        this.serviceCache = plugin.getServiceCache();
        this.startGraceMillis = plugin.getConfig().getLong("quickjoin.start-grace", 20) * 1000L;
        this.queueTimeoutMillis = plugin.getConfig().getLong("quickjoin.queue-timeout", 300) * 1000L;
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::tick, INTERVAL_TICKS, INTERVAL_TICKS);
        Bukkit.getScheduler().runTaskTimer(plugin, this::showStatus, 20L, 20L);
    }

    // ---------------------------------------------------------------- players (main thread)

    /**
     * Puts a player into the queue of a variant (call from the main thread). A player who already
     * waits switches to the new variant.
     */
    public void request(Player player, QuickJoinVariant variant) {
        UUID uniqueId = player.getUniqueId();
        long now = System.currentTimeMillis();

        Long last = this.lastRequest.put(uniqueId, now);
        if (last != null && now - last < REQUEST_COOLDOWN_MILLIS) {
            player.sendMessage(Messages.error(PREFIX, "Bitte warte einen Moment"));
            return;
        }
        Waiting current = this.waiting.get(uniqueId);
        if (current != null && current.variant().id().equals(variant.id())) {
            player.sendMessage(Messages.info(PREFIX, "Du wartest bereits auf ", Messages.hl(variant.displayName())));
            return;
        }

        CrimxAPI api = CrimxAPI.get();
        String lobby = api.network().getCurrentServerName();
        api.async(() -> {
            Party party = api.parties().getParty(uniqueId);
            if (party != null && !party.isLeader(uniqueId)) {
                return party;
            }
            api.queue().join(new QueueEntry(uniqueId, variant.id(), party != null ? party.size() : 1, lobby, now));
            return party;
        }).whenComplete((party, error) -> Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (error != null) {
                this.plugin.getLogger().log(Level.WARNING, "Could not queue " + player.getName(), error);
                player.sendMessage(Messages.error(PREFIX, "Du konntest nicht in die Warteschlange gesetzt werden"));
                return;
            }
            if (party != null && !party.isLeader(uniqueId)) {
                player.sendMessage(Messages.error(PREFIX, "Nur der Leader deiner Party kann ein Spiel suchen"));
                return;
            }
            if (!player.isOnline()) {
                api.async(() -> api.queue().remove(uniqueId));
                return;
            }
            this.waiting.put(uniqueId, new Waiting(variant, now));
            player.getInventory().setItem(LobbyPlayerManager.SLOT_QUEUE, leaveItem(variant));
            player.sendMessage(Messages.info(PREFIX, "Du wartest auf ", Messages.hl(variant.displayName()),
                    ". Du wirst verbunden, sobald ein Platz frei ist"));
            if (party != null) {
                api.async(() -> api.parties().broadcast(party, Messages.info(Prefix.PARTY, "Deine Party wartet auf ",
                        Messages.hl(variant.displayName()))));
            }
        }));
    }

    /** Takes a player out of the queue without a message, e.g. when they pick a server themselves */
    public void leaveSilently(Player player) {
        UUID uniqueId = player.getUniqueId();
        if (this.waiting.remove(uniqueId) != null) {
            player.getInventory().clear(LobbyPlayerManager.SLOT_QUEUE);
            CrimxAPI.get().async(() -> CrimxAPI.get().queue().remove(uniqueId));
        }
    }

    /** Takes a player out of the queue (leave item) */
    public void leave(Player player) {
        UUID uniqueId = player.getUniqueId();
        if (this.waiting.remove(uniqueId) == null) {
            return;
        }
        player.getInventory().clear(LobbyPlayerManager.SLOT_QUEUE);
        player.sendMessage(Messages.info(PREFIX, "Du hast die Warteschlange verlassen"));
        CrimxAPI.get().async(() -> CrimxAPI.get().queue().remove(uniqueId));
    }

    /** @return players waiting network wide for a variant (party members included) */
    public int getWaiting(QuickJoinVariant variant) {
        return this.counts.getOrDefault(variant.id(), 0);
    }

    /** servers an admin started for setting up never take part in the quick join */
    public static boolean isGameServer(ServerInfo service) {
        return !service.booleanProperty(SetupMode.PROPERTY, false);
    }

    public boolean isWaiting(Player player) {
        return this.waiting.containsKey(player.getUniqueId());
    }

    /** Gives the leave item again after the hotbar was rebuilt */
    public void giveItem(Player player) {
        Waiting entry = this.waiting.get(player.getUniqueId());
        if (entry != null) {
            player.getInventory().setItem(LobbyPlayerManager.SLOT_QUEUE, leaveItem(entry.variant()));
        }
    }

    public void handleQuit(Player player) {
        UUID uniqueId = player.getUniqueId();
        this.lastRequest.remove(uniqueId);
        if (this.waiting.remove(uniqueId) != null) {
            CrimxAPI.get().async(() -> CrimxAPI.get().queue().remove(uniqueId));
        }
    }

    // action bar of every waiting player of this lobby
    private void showStatus() {
        long now = System.currentTimeMillis();
        this.waiting.forEach((uniqueId, entry) -> {
            Player player = Bukkit.getPlayer(uniqueId);
            if (player == null) {
                return;
            }
            int players = Math.max(1, this.counts.getOrDefault(entry.variant().id(), 1));
            long seconds = (now - entry.since()) / 1000;
            player.sendActionBar(Messages.join(NamedTextColor.GRAY, Messages.text("Warteschlange", NamedTextColor.AQUA),
                    Prefix.SEPARATOR, Messages.hl(entry.variant().displayName()),
                    Prefix.SEPARATOR, players + " wartend",
                    Prefix.SEPARATOR, String.format("%d:%02d", seconds / 60, seconds % 60)));
        });
    }

    private static ItemStack leaveItem(QuickJoinVariant variant) {
        return new ItemBuilder(Material.BARRIER)
                .setName(Messages.itemName("Warteschlange verlassen", NamedTextColor.RED))
                .setLore(Component.text().append(Messages.item("Spiel", NamedTextColor.GRAY)).append(Prefix.SEPARATOR)
                        .append(Messages.item(variant.displayName(), NamedTextColor.YELLOW)).build())
                .toItemStack();
    }

    // ---------------------------------------------------------------- queue handling (async)

    private void tick() {
        try {
            CrimxAPI api = CrimxAPI.get();
            Map<String, Integer> counts = api.queue().countPlayers();
            this.counts = counts;
            this.syncLocal(api);

            List<ServerInfo> all = null;
            for (String variantId : counts.keySet()) {
                QuickJoinVariant variant = this.plugin.getGameVariants().byId(variantId);
                if (variant == null || !api.getMongoDB().tryClaim("queue-handling:" + variantId, HANDLING_CLAIM_MILLIS)) {
                    continue;
                }
                if (all == null) {
                    all = this.serviceCache.refresh();
                }
                this.handle(api, variant, all);
            }
        } catch (RuntimeException exception) {
            this.plugin.getLogger().log(Level.WARNING, "Could not process the queue", exception);
        }
    }

    // players of this lobby who were connected or dropped by another lobby lose their leave item
    private void syncLocal(CrimxAPI api) {
        if (this.waiting.isEmpty()) {
            return;
        }
        Set<UUID> local = new HashSet<>(this.waiting.keySet());
        local.removeAll(api.queue().get(local).keySet());
        if (local.isEmpty()) {
            return;
        }
        Bukkit.getScheduler().runTask(this.plugin, () -> local.forEach(uniqueId -> {
            if (this.waiting.remove(uniqueId) == null) {
                return;
            }
            Player player = Bukkit.getPlayer(uniqueId);
            if (player != null) {
                player.getInventory().clear(LobbyPlayerManager.SLOT_QUEUE);
            }
        }));
    }

    /**
     * Hands the free places of the open rounds of a variant to its queue, creates new matches on
     * servers with free match slots for the players left over, and starts a server if that is not
     * enough and none is starting.
     */
    private void handle(CrimxAPI api, QuickJoinVariant variant, List<ServerInfo> all) {
        List<ServerInfo> services = all.stream().filter(variant.matches()).filter(QuickJoinService::isGameServer).toList();
        // the fullest open round first, so rounds fill up instead of spreading the players
        List<Place> places = new ArrayList<>(ServiceCache.matchesOf(variant, all, this.serviceCache.getMatches()).stream()
                .filter(round -> round.isJoinable() && !(round.isServer() && round.state() == MatchState.LOADING))
                .sorted(Comparator.comparingInt((MatchInfo round) -> round.players().size()).reversed())
                .map(round -> new Place(round, round.freeSlots()))
                .toList());

        long now = System.currentTimeMillis();
        List<QueueEntry> leftOver = new ArrayList<>();
        for (QueueEntry entry : api.queue().entries(variant.id())) {
            UUID uniqueId = entry.uniqueId();
            if (now - entry.since() > this.queueTimeoutMillis) {
                if (api.queue().remove(uniqueId)) {
                    api.network().sendMessage(uniqueId, Messages.error(PREFIX, "Es wurde kein Platz für ",
                            Messages.hl(variant.displayName()), " gefunden. Versuche es später erneut"));
                }
                continue;
            }
            // left the network or the lobby without the lobby noticing (e.g. a crash)
            if (!Objects.equals(api.network().getServerName(uniqueId), entry.lobby())) {
                api.queue().remove(uniqueId);
                continue;
            }
            Place place = places.stream().filter(candidate -> candidate.free >= entry.size()).findFirst().orElse(null);
            if (place == null) {
                leftOver.add(entry);
                continue;
            }
            if (api.queue().remove(uniqueId)) {
                place.free -= entry.size();
                api.network().sendMessage(uniqueId, Messages.info(PREFIX, "Du wirst mit ", Messages.hl(place.round.id()), " verbunden"));
                api.matchRouter().send(uniqueId, place.round, MatchRole.PLAY);
            }
        }

        int waiting = this.createMatches(api, variant, all, leftOver);
        if (waiting > 0 && waiting > this.startingCapacity(services)
                && api.getMongoDB().tryClaim("queue-start:" + variant.id(), this.startGraceMillis)) {
            this.startService(api, services, variant);
        }
    }

    /**
     * Opens new matches on servers that run matches and have free match slots.
     *
     * @return players that are still waiting afterwards
     */
    private int createMatches(CrimxAPI api, QuickJoinVariant variant, List<ServerInfo> all, List<QueueEntry> entries) {
        // fill the busiest servers first, so empty ones can stop
        List<Host> hosts = new ArrayList<>(all.stream()
                .filter(server -> server.task().equalsIgnoreCase(variant.task()) && ServiceCache.isMatchServer(server)
                        && server.online() && isGameServer(server) && server.intProperty("match-capacity", 0) > 0)
                .sorted(Comparator.comparingInt((ServerInfo server) -> server.intProperty("match-capacity", 0)))
                .map(server -> new Host(server.name(), server.intProperty("match-capacity", 0)))
                .toList());
        int slots = estimatedSlots(variant);
        int waiting = 0;
        NewMatch open = null;
        for (QueueEntry entry : entries) {
            if (entry.size() > slots) {
                waiting += entry.size();
                continue;
            }
            if (open == null || open.free < entry.size()) {
                Host host = hosts.stream().filter(candidate -> candidate.capacity > 0).findFirst().orElse(null);
                if (host == null) {
                    waiting += entry.size();
                    continue;
                }
                host.capacity--;
                open = new NewMatch(host.server, api.matchIds().next(variant.task()), slots);
            }
            if (api.queue().remove(entry.uniqueId())) {
                open.free -= entry.size();
                api.network().sendMessage(entry.uniqueId(), Messages.info(PREFIX, "Du wirst mit ", Messages.hl(open.id), " verbunden"));
                api.matchRouter().sendTo(List.of(entry.uniqueId()), open.server, open.id, MatchRole.PLAY, variant.id(),
                        variant.startProperties());
            }
        }
        return waiting;
    }

    /**
     * Slots of a new match, read from the size in the variant ({@code 8x2} = 16). The real size is
     * known once the server published the match; until then the queue only fills this many.
     */
    private static int estimatedSlots(QuickJoinVariant variant) {
        for (Object value : variant.startProperties().values()) {
            Matcher matcher = SIZE.matcher(String.valueOf(value));
            if (matcher.matches()) {
                return Integer.parseInt(matcher.group(1)) * Integer.parseInt(matcher.group(2));
            }
        }
        return DEFAULT_SLOTS;
    }

    /** an open round with its places left in this round of handling */
    private static final class Place {
        private final MatchInfo round;
        private int free;

        private Place(MatchInfo round, int free) {
            this.round = round;
            this.free = free;
        }
    }

    /** a server with free match slots */
    private static final class Host {
        private final String server;
        private int capacity;

        private Host(String server, int capacity) {
            this.server = server;
            this.capacity = capacity;
        }
    }

    /** a match created in this round of handling */
    private static final class NewMatch {
        private final String server;
        private final String id;
        private int free;

        private NewMatch(String server, String id, int free) {
            this.server = server;
            this.id = id;
            this.free = free;
        }
    }

    /**
     * Places of servers that will soon be joinable: booting ones and empty ones that are not joinable
     * yet (map or world still loading). A server whose size is not known yet counts as big enough.
     */
    private int startingCapacity(List<ServerInfo> services) {
        long capacity = services.stream()
                .filter(service -> service.starting() || (service.online() && service.inGame() && service.onlineCount() == 0))
                .mapToLong(service -> service.maxPlayers() > 0 ? service.maxPlayers() : Integer.MAX_VALUE)
                .sum();
        return (int) Math.min(capacity, Integer.MAX_VALUE);
    }

    private void startService(CrimxAPI api, List<ServerInfo> services, QuickJoinVariant variant) {
        // a prepared service of the variant which was never started is used before a new one is created
        ServerInfo prepared = services.stream().filter(ServerInfo::prepared).findFirst().orElse(null);
        if (prepared != null) {
            api.network().startPreparedServer(prepared.name());
            return;
        }
        String started = api.network().startServer(variant.task(), variant.startProperties());
        if (started == null) {
            this.plugin.getLogger().warning("Could not start a server of task '" + variant.task() + "'");
            // the next lobby may try again right away
            api.getMongoDB().releaseClaim("queue-start:" + variant.id());
        } else {
            this.plugin.getLogger().info("Started " + started + " for the queue of " + variant.id());
        }
    }
}
