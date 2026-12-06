package de.fel1x.teamcrimx.crimxpaper.game.match;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.match.MatchAssignment;
import de.fel1x.teamcrimx.crimxapi.match.MatchInfo;
import de.fel1x.teamcrimx.crimxapi.match.MatchRole;
import de.fel1x.teamcrimx.crimxapi.match.MatchRouter;
import de.fel1x.teamcrimx.crimxapi.match.MatchService;
import de.fel1x.teamcrimx.crimxapi.match.MatchState;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.GamePlayers;
import de.fel1x.teamcrimx.crimxpaper.game.LobbyTransfer;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * All matches of a game server. Created once by the game plugin (not on setup servers).
 * <ul>
 *     <li>takes the assignment of every arriving player and puts them into their match, creating
 *     it if needed; players without assignment rejoin their round or get an open match</li>
 *     <li>hides players of different matches from each other and keeps chat, join, quit and death
 *     messages inside the match</li>
 *     <li>publishes the matches ({@link MatchService}) and the free capacity of the server</li>
 *     <li>closes empty matches, stops taking new ones after {@code recycle-after} matches and
 *     stops the server once the last one is over (drain)</li>
 * </ul>
 * Main thread only, except where noted.
 *
 * @param <M> the match class of the game
 */
public final class MatchManager<M extends GameMatch> implements Listener {

    private static final long CHECK_TICKS = 100L;
    /** players without a match are kicked after this long (the lobby transfer failed) */
    private static final long LIMBO_KICK_TICKS = 20L * 15;
    /** slots of a server that runs several matches */
    private static final int SERVER_SLOTS = 200;

    private static volatile @Nullable MatchManager<?> current;

    private final Plugin plugin;
    private final MatchSettings settings;
    private final MatchGame<M> game;
    private final String serverName;
    private final long startedAt = System.currentTimeMillis();

    private final Map<String, M> matches = new LinkedHashMap<>();
    /** read by the chat thread */
    private final Map<UUID, M> playerIndex = new ConcurrentHashMap<>();
    private final Map<World, M> worldIndex = new HashMap<>();
    /** assignments taken at login, used at join */
    private final Map<UUID, MatchAssignment> pending = new ConcurrentHashMap<>();
    /** players who left a running round they may come back to: player -> match id */
    private final Map<UUID, String> rejoin = new HashMap<>();
    private final List<BukkitTask> tasks = new ArrayList<>();

    private int created;
    private boolean draining;
    private boolean publishScheduled;

    public MatchManager(Plugin plugin, MatchSettings settings, MatchGame<M> game) {
        this.plugin = plugin;
        this.settings = settings;
        this.game = game;
        this.serverName = CrimxAPI.get().network().getCurrentServerName();

        if (Bukkit.getMaxPlayers() < SERVER_SLOTS) {
            Bukkit.setMaxPlayers(SERVER_SLOTS);
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        CrimxAPI.get().network().addServerMessageListener(MatchRouter.CHANNEL_ASSIGN, this::onAssignMessage);
        this.tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, this::check, CHECK_TICKS, CHECK_TICKS));
        long heartbeat = MatchService.HEARTBEAT_MILLIS / 50;
        this.tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, this::publishNow, 20L, heartbeat));
        current = this;
    }

    /** @return the match manager of this server, {@code null} if it does not run matches */
    public static @Nullable MatchManager<?> current() {
        return current;
    }

    /** Closes every match and removes them from the network (plugin disable) */
    public void shutdown() {
        HandlerList.unregisterAll(this);
        this.tasks.forEach(BukkitTask::cancel);
        for (M match : List.copyOf(this.matches.values())) {
            match.markClosed();
            try {
                match.close0();
            } catch (RuntimeException exception) {
                this.plugin.getLogger().log(Level.SEVERE, "Match " + match.id() + " could not be closed", exception);
            }
            match.tasks().cancelAll();
        }
        this.matches.clear();
        String server = this.serverName;
        CrimxAPI.get().async(() -> CrimxAPI.get().matches().removeAll(server));
        current = null;
    }

    // ---------------------------------------------------------------- queries

    public Collection<M> matches() {
        return Collections.unmodifiableCollection(this.matches.values());
    }

    public @Nullable M byId(String id) {
        M match = this.matches.get(id);
        if (match != null) {
            return match;
        }
        return this.matches.values().stream().filter(candidate -> candidate.id().equalsIgnoreCase(id)).findFirst().orElse(null);
    }

    /** @return the match the player plays, watches or waits for; safe on any thread */
    public @Nullable M byPlayer(Player player) {
        return this.playerIndex.get(player.getUniqueId());
    }

    public @Nullable M byPlayer(UUID uniqueId) {
        return this.playerIndex.get(uniqueId);
    }

    public @Nullable M byWorld(World world) {
        return this.worldIndex.get(world);
    }

    public @Nullable M byEntity(Entity entity) {
        return entity instanceof Player player ? this.byPlayer(player) : this.byWorld(entity.getWorld());
    }

    /**
     * @param variant {@code null} for any variant
     * @return the fullest match players can join, {@code null} if none
     */
    public @Nullable M findOpen(@Nullable String variant) {
        return this.matches.values().stream()
                .filter(match -> match.isJoinable() && (variant == null || match.variant().equalsIgnoreCase(variant)))
                .max(Comparator.comparingInt(match -> match.players().size() + match.arriving().size()))
                .orElse(null);
    }

    public @Nullable MatchLobbies lobbies() {
        return this.game.lobbies();
    }

    public MatchSettings settings() {
        return this.settings;
    }

    /** @return how many new matches the server takes right now */
    public int capacity() {
        if (this.draining) {
            return 0;
        }
        if (this.settings.minTps() > 0 && Bukkit.getTPS()[0] < this.settings.minTps()) {
            return 0;
        }
        return Math.max(0, this.settings.max() - this.matches.size());
    }

    public boolean isDraining() {
        return this.draining;
    }

    /** @return matches created since the server started */
    public int createdCount() {
        return this.created;
    }

    // ---------------------------------------------------------------- creating and closing

    /**
     * Creates a match. Without an id a new one is fetched from the database first.
     * The limit of the server is not checked here - callers ask {@link #capacity()} first; matches
     * that players were already assigned to are always created.
     *
     * @return completes on the main thread with the (still loading) match
     */
    public CompletableFuture<M> create(MatchSpec spec) {
        if (spec.id() != null) {
            return CompletableFuture.completedFuture(this.createNow(spec));
        }
        CompletableFuture<M> future = new CompletableFuture<>();
        String task = CrimxAPI.get().network().getCurrentTaskName();
        CrimxAPI.get().async(() -> CrimxAPI.get().matchIds().next(task)).whenComplete((id, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                future.completeExceptionally(throwable);
            } else {
                future.complete(this.createNow(spec.withId(id)));
            }
        }));
        return future;
    }

    private M createNow(MatchSpec spec) {
        String id = java.util.Objects.requireNonNull(spec.id());
        M existing = this.matches.get(id);
        if (existing != null) {
            return existing;
        }
        M match = this.game.createMatch(new MatchContext(this.plugin, this, id, spec));
        this.matches.put(id, match);
        this.created++;
        this.plugin.getLogger().info("Match " + id + " (" + spec.variant() + ") created");
        this.publishSoon();

        CompletableFuture<Void> loading;
        try {
            loading = match.startLoading();
        } catch (RuntimeException exception) {
            loading = CompletableFuture.failedFuture(exception);
        }
        loading.whenComplete((ignored, throwable) -> Tasks.sync(() -> this.loaded(match, throwable)));
        return match;
    }

    private void loaded(M match, @Nullable Throwable throwable) {
        if (match.isClosed()) {
            return;
        }
        if (throwable != null) {
            this.plugin.getLogger().log(Level.SEVERE, "Match " + match.id() + " could not be loaded", throwable);
            for (Player player : List.copyOf(match.arriving())) {
                player.sendMessage(Messages.error(Prefix.NETWORK, "Die Runde konnte nicht geladen werden"));
            }
            this.closeMatch(match);
            return;
        }
        match.markLoaded();
        this.publishSoon();
        for (Player player : List.copyOf(match.arriving())) {
            match.arriving().remove(player);
            if (player.isOnline() && this.playerIndex.get(player.getUniqueId()) == match) {
                this.enter(player, match, MatchRole.PLAY, false);
            }
        }
    }

    /** Ends a match: everybody goes to a lobby, worlds and tasks are freed */
    void closeMatch(GameMatch match) {
        if (match.isClosed()) {
            return;
        }
        match.markClosed();
        List<Player> everyone = new ArrayList<>(match.members());
        everyone.addAll(match.arriving());
        try {
            match.close0();
        } catch (RuntimeException exception) {
            this.plugin.getLogger().log(Level.SEVERE, "Match " + match.id() + " could not be closed cleanly", exception);
        }
        for (Player player : everyone) {
            this.playerIndex.remove(player.getUniqueId());
            match.removeMember(player);
            this.toLimbo(player);
        }
        if (!everyone.isEmpty()) {
            this.sendToLobby(everyone.stream().map(Player::getUniqueId).toList());
        }
        match.tasks().cancelAll();
        for (World world : List.copyOf(match.worlds())) {
            this.worldIndex.remove(world);
            this.unload(world, 3);
        }
        this.matches.remove(match.id());
        this.rejoin.values().removeIf(id -> id.equals(match.id()));
        this.plugin.getLogger().info("Match " + match.id() + " closed");
        this.publishSoon();
        this.checkDrain();
    }

    private void unload(World world, int attempts) {
        if (Bukkit.getWorld(world.getUID()) == null) {
            return;
        }
        for (Player player : List.copyOf(world.getPlayers())) {
            this.toLimbo(player);
        }
        if (!Bukkit.unloadWorld(world, false) && attempts > 1) {
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.unload(world, attempts - 1), 40L);
        }
    }

    /** Takes no new matches; the server stops when the last match is over */
    public void drain() {
        if (!this.draining) {
            this.draining = true;
            this.plugin.getLogger().info("Draining - no new matches, stopping after the last one");
            this.publishSoon();
            this.checkDrain();
        }
    }

    private void checkDrain() {
        if (!this.draining || !this.matches.isEmpty()) {
            return;
        }
        List<UUID> remaining = Bukkit.getOnlinePlayers().stream().map(Player::getUniqueId).toList();
        if (!remaining.isEmpty()) {
            this.sendToLobby(remaining);
        }
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> Bukkit.getServer().shutdown(), remaining.isEmpty() ? 1L : 100L);
    }

    // ---------------------------------------------------------------- moving players

    /**
     * Puts a player into a match, leaving their current one. A loading match keeps the player
     * waiting; a running one takes new players as spectators.
     */
    public void move(Player player, M match, MatchRole role) {
        this.admit(player, match, role, false);
    }

    private void admit(Player player, M match, MatchRole role, boolean rejoining) {
        UUID uniqueId = player.getUniqueId();
        M before = this.playerIndex.get(uniqueId);
        if (before == match && (match.contains(player) || match.arriving().contains(player))) {
            return;
        }
        if (before != null) {
            this.leave(player, before);
        }
        if (match.isClosed()) {
            this.toLobby(player, "Diese Runde ist bereits vorbei");
            return;
        }
        this.playerIndex.put(uniqueId, match);
        if (match.state() == MatchState.LOADING) {
            match.arriving().add(player);
            this.toLimbo(player);
            player.sendActionBar(Messages.text("Die Runde wird vorbereitet", net.kyori.adventure.text.format.NamedTextColor.GRAY));
            this.publishSoon();
            return;
        }
        this.enter(player, match, role, rejoining);
    }

    private void enter(Player player, M match, MatchRole role, boolean rejoining) {
        MatchRole effective = role;
        switch (match.state()) {
            case WAITING -> {
                if (match.players().size() >= match.maxPlayers()) {
                    this.playerIndex.remove(player.getUniqueId());
                    this.toLobby(player, "Diese Runde ist bereits voll");
                    return;
                }
                effective = MatchRole.PLAY;
            }
            case RUNNING -> {
                if (!rejoining) {
                    effective = MatchRole.SPECTATE;
                }
            }
            case ENDING -> {
                this.playerIndex.remove(player.getUniqueId());
                this.toLobby(player, "Diese Runde ist bereits vorbei");
                return;
            }
            default -> {
            }
        }
        this.playerIndex.put(player.getUniqueId(), match);
        match.addMember(player, effective);
        this.updateVisibility(player);
        try {
            match.join(player, effective, rejoining);
        } catch (RuntimeException exception) {
            this.plugin.getLogger().log(Level.SEVERE, "Join of " + player.getName() + " into " + match.id() + " failed", exception);
        }
        this.publishSoon();

        if (effective == MatchRole.PLAY && !rejoining && match.state() == MatchState.WAITING) {
            MatchInfo info = match.info();
            UUID uniqueId = player.getUniqueId();
            Tasks.async(() -> CrimxAPI.get().parties().followLeaderIntoMatch(uniqueId, info));
        }
    }

    /** Removes a player from their match (quit or move) */
    private void leave(Player player, M match) {
        UUID uniqueId = player.getUniqueId();
        this.playerIndex.remove(uniqueId);
        if (match.contains(player)) {
            if (match.state() == MatchState.RUNNING && match.isPlaying(player) && match.allowsRejoin(uniqueId)) {
                this.rejoin.put(uniqueId, match.id());
            }
            try {
                match.quit(player);
            } catch (RuntimeException exception) {
                this.plugin.getLogger().log(Level.SEVERE, "Quit of " + player.getName() + " from " + match.id() + " failed", exception);
            }
        }
        match.removeMember(player);
        this.publishSoon();
    }

    private void route(Player player) {
        UUID uniqueId = player.getUniqueId();
        MatchAssignment assignment = this.pending.remove(uniqueId);
        if (assignment != null) {
            this.apply(player, assignment);
            return;
        }
        String rejoinId = this.rejoin.remove(uniqueId);
        M old = rejoinId != null ? this.matches.get(rejoinId) : null;
        if (old != null && old.state() == MatchState.RUNNING && old.allowsRejoin(uniqueId)) {
            this.admit(player, old, MatchRole.PLAY, true);
            return;
        }
        M open = this.findOpen(null);
        if (open != null) {
            this.admit(player, open, MatchRole.PLAY, false);
            return;
        }
        if (this.capacity() > 0) {
            this.toLimbo(player);
            this.create(this.game.defaultSpec()).whenComplete((match, throwable) -> {
                if (throwable != null) {
                    this.plugin.getLogger().log(Level.SEVERE, "Default match could not be created", throwable);
                    this.toLobby(player, "Die Runde konnte nicht geladen werden");
                } else if (player.isOnline() && this.playerIndex.get(uniqueId) == null) {
                    this.admit(player, match, MatchRole.PLAY, false);
                }
            });
            return;
        }
        this.toLobby(player, "Auf diesem Server ist gerade keine Runde frei");
    }

    private void apply(Player player, MatchAssignment assignment) {
        UUID uniqueId = player.getUniqueId();
        M match = this.matches.get(assignment.matchId());
        if (match == null) {
            match = this.createNow(new MatchSpec(assignment.matchId(), assignment.variant(), assignment.properties()));
        }
        // a player who left a running round comes back as player, even when sent as spectator
        boolean rejoining = assignment.matchId().equals(this.rejoin.get(uniqueId)) && match.state() == MatchState.RUNNING
                && match.allowsRejoin(uniqueId);
        this.rejoin.remove(uniqueId);
        this.admit(player, match, rejoining ? MatchRole.PLAY : assignment.role(), rejoining);
    }

    // network thread
    private void onAssignMessage(Map<String, String> payload) {
        UUID uniqueId;
        try {
            uniqueId = UUID.fromString(payload.getOrDefault("player", ""));
        } catch (IllegalArgumentException exception) {
            return;
        }
        String server = this.serverName;
        CrimxAPI.get().async(() -> CrimxAPI.get().assignments().take(uniqueId, server)).thenAccept(assignment -> Tasks.sync(() -> {
            Player player = Bukkit.getPlayer(uniqueId);
            if (assignment == null) {
                return;
            }
            if (player == null) {
                // the connect came first after all - use it at join
                this.pending.put(uniqueId, assignment);
                return;
            }
            this.apply(player, assignment);
        }));
    }

    // ---------------------------------------------------------------- limbo, lobby, visibility

    /** Players between matches stand invisible at the spawn of the main world */
    private void toLimbo(Player player) {
        GamePlayers.reset(player);
        player.setGameMode(GameMode.ADVENTURE);
        player.teleport(Bukkit.getWorlds().getFirst().getSpawnLocation());
        this.updateVisibility(player);
    }

    private void toLobby(Player player, String reason) {
        player.sendMessage(Messages.error(Prefix.NETWORK, reason));
        this.toLimbo(player);
        this.sendToLobby(List.of(player.getUniqueId()));
    }

    private void sendToLobby(List<UUID> players) {
        LobbyTransfer.send(players, this.settings.lobbyTask());
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            for (UUID uniqueId : players) {
                Player player = Bukkit.getPlayer(uniqueId);
                if (player != null && this.playerIndex.get(uniqueId) == null) {
                    player.kick(Component.text("Der Server startet neu"));
                }
            }
        }, LIMBO_KICK_TICKS);
    }

    /** Shows the player to the members of their match and hides everybody else (both directions) */
    public void updateVisibility(Player player) {
        M mine = this.playerIndex.get(player.getUniqueId());
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other == player) {
                continue;
            }
            M theirs = this.playerIndex.get(other.getUniqueId());
            if (mine != null && mine == theirs) {
                player.showPlayer(this.plugin, other);
                other.showPlayer(this.plugin, player);
            } else {
                player.hidePlayer(this.plugin, other);
                other.hidePlayer(this.plugin, player);
            }
        }
    }

    // ---------------------------------------------------------------- worlds (GameMatch)

    @SuppressWarnings("unchecked")
    void indexWorld(World world, GameMatch match) {
        this.worldIndex.put(world, (M) match);
    }

    void unindexWorld(World world) {
        this.worldIndex.remove(world);
    }

    // ---------------------------------------------------------------- publishing

    /** Publishes the matches within a second; repeated calls are bundled */
    public void publishSoon() {
        if (!this.publishScheduled) {
            this.publishScheduled = true;
            Bukkit.getScheduler().runTaskLater(this.plugin, this::publishNow, 20L);
        }
    }

    private void publishNow() {
        this.publishScheduled = false;
        if (current != this) {
            return;
        }
        List<MatchInfo> infos = this.matches.values().stream().filter(match -> !match.isClosed()).map(GameMatch::info).toList();
        int capacity = this.capacity();
        boolean joinable = capacity > 0 || this.matches.values().stream().anyMatch(GameMatch::isJoinable);
        String server = this.serverName;
        int slots = Bukkit.getMaxPlayers();
        CrimxAPI api = CrimxAPI.get();
        api.async(() -> {
            api.matches().publish(server, infos);
            api.network().publishServerState(infos.size() + (infos.size() == 1 ? " Runde" : " Runden"), slots, joinable,
                    Map.of("matches", true, "match-capacity", capacity, "match-count", infos.size()));
        });
    }

    // ---------------------------------------------------------------- periodic check

    private void check() {
        long now = System.currentTimeMillis();
        long emptyLimit = this.settings.emptyCloseSeconds() * 1000L;
        for (M match : List.copyOf(this.matches.values())) {
            long emptySince = match.emptySince();
            if (emptySince > 0 && match.state() != MatchState.LOADING && now - emptySince >= emptyLimit) {
                this.closeMatch(match);
            }
        }
        if (!this.draining) {
            boolean enoughMatches = this.settings.recycleAfter() > 0 && this.created >= this.settings.recycleAfter();
            boolean oldEnough = this.settings.recycleHours() > 0 && now - this.startedAt >= this.settings.recycleHours() * 3_600_000L;
            if (enoughMatches || oldEnough) {
                this.drain();
            }
        }
    }

    // ---------------------------------------------------------------- events

    @EventHandler(priority = EventPriority.HIGH)
    public void on(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return;
        }
        MatchAssignment assignment = CrimxAPI.get().assignments().take(event.getUniqueId(), this.serverName);
        if (assignment != null) {
            this.pending.put(event.getUniqueId(), assignment);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void on(PlayerJoinEvent event) {
        event.joinMessage(null);
        Player player = event.getPlayer();
        this.toLimbo(player);
        this.route(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void on(PlayerQuitEvent event) {
        Component message = event.quitMessage();
        event.quitMessage(null);
        Player player = event.getPlayer();
        this.pending.remove(player.getUniqueId());
        M match = this.playerIndex.get(player.getUniqueId());
        if (match == null) {
            return;
        }
        this.leave(player, match);
        if (message != null) {
            match.broadcast(message);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void on(PlayerDeathEvent event) {
        Component message = event.deathMessage();
        event.deathMessage(null);
        M match = this.playerIndex.get(event.getPlayer().getUniqueId());
        if (message != null && match != null) {
            match.broadcast(message);
        }
    }

    @EventHandler
    public void on(PlayerAdvancementDoneEvent event) {
        event.message(null);
    }

    // async chat thread: only the concurrent player index is read
    @EventHandler(priority = EventPriority.LOWEST)
    public void on(AsyncChatEvent event) {
        M match = this.playerIndex.get(event.getPlayer().getUniqueId());
        event.viewers().removeIf(viewer -> viewer instanceof Player other && this.playerIndex.get(other.getUniqueId()) != match);
    }
}
