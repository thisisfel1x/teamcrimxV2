package de.fel1x.teamcrimx.crimxpaper.game.match;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.match.MatchInfo;
import de.fel1x.teamcrimx.crimxapi.match.MatchRole;
import de.fel1x.teamcrimx.crimxapi.match.MatchState;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.ForwardingAudience;
import net.kyori.adventure.text.Component;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * One round of a game on a server that runs several rounds at once. Players of different matches
 * never see or hear each other: every match has its own worlds, its own {@link #audience()} and its
 * own tasks ({@link #tasks()}); the {@link MatchManager} hides players of other matches.
 * <p>
 * Game code of a match game never uses {@code Bukkit.broadcast}, {@code Bukkit.getOnlinePlayers()}
 * or the main world - only the players, audience and worlds of its match. Main thread only.
 */
public abstract class GameMatch {

    private final MatchContext context;
    private final MatchTasks tasks;
    private final Set<Player> players = new LinkedHashSet<>();
    private final Set<Player> spectators = new LinkedHashSet<>();
    /** players who were sent to the match while it was loading */
    private final Set<Player> arriving = new LinkedHashSet<>();
    private final Set<World> worlds = new LinkedHashSet<>();
    private final Audience audience = (ForwardingAudience) this::members;
    private final long createdAt = System.currentTimeMillis();
    private MatchState state = MatchState.LOADING;
    private long emptySince = System.currentTimeMillis();
    private boolean closed;

    protected GameMatch(MatchContext context) {
        this.context = context;
        this.tasks = new MatchTasks(context.plugin());
    }

    // ---------------------------------------------------------------- hooks of the game

    /**
     * Loads worlds and everything else the match needs. The match becomes {@link MatchState#WAITING}
     * when the future completes; a failed future closes the match.
     */
    protected abstract CompletableFuture<Void> load();

    /**
     * A player entered the match (worlds are loaded). The game teleports them, gives items, sends
     * the join message to {@link #audience()}.
     *
     * @param rejoin {@code true} if the player comes back into the running round ({@link #canRejoin})
     */
    protected abstract void onJoin(Player player, MatchRole role, boolean rejoin);

    /**
     * A player left the match: quit, moved to another match or the match closes. Called before the
     * player is removed from {@link #players()}/{@link #spectators()}. The game sends the quit
     * message itself; the vanilla message is dropped.
     */
    protected abstract void onQuit(Player player);

    /** @return {@code true} if the player may come back into the running round after leaving */
    protected boolean canRejoin(UUID uniqueId) {
        return false;
    }

    /** The match closes: stop timers, remove scoreboards. Worlds and tasks are handled afterwards */
    protected void onClose() {
    }

    /** @return slots for playing players */
    public abstract int maxPlayers();

    public @Nullable String mapName() {
        return null;
    }

    /** @return short description for menus, e.g. {@code Lighthouse 8x1} */
    public String motd() {
        return "";
    }

    /** @return values shown to the network (mode, size, ...) */
    public Map<String, Object> properties() {
        return this.context.spec().properties();
    }

    // ---------------------------------------------------------------- state

    public final String id() {
        return this.context.id();
    }

    public final String variant() {
        return this.context.spec().variant();
    }

    public final MatchSpec spec() {
        return this.context.spec();
    }

    public final Plugin plugin() {
        return this.context.plugin();
    }

    public final MatchManager<?> manager() {
        return this.context.manager();
    }

    public final MatchState state() {
        return this.state;
    }

    /** Changes the state and tells the network */
    protected final void setState(MatchState state) {
        if (this.state != state) {
            this.state = state;
            this.changed();
        }
    }

    public final long createdAt() {
        return this.createdAt;
    }

    public final boolean isClosed() {
        return this.closed;
    }

    /** @return {@code true} if players can be sent here to play */
    public boolean isJoinable() {
        return !this.closed && this.state.isJoinable() && this.players.size() + this.arriving.size() < this.maxPlayers();
    }

    // ---------------------------------------------------------------- players

    /** @return the playing players (online) */
    public final Set<Player> players() {
        return Collections.unmodifiableSet(this.players);
    }

    public final Set<Player> spectators() {
        return Collections.unmodifiableSet(this.spectators);
    }

    /** @return players and spectators */
    public final List<Player> members() {
        List<Player> members = new ArrayList<>(this.players.size() + this.spectators.size());
        members.addAll(this.players);
        members.addAll(this.spectators);
        return members;
    }

    public final boolean contains(Player player) {
        return this.players.contains(player) || this.spectators.contains(player);
    }

    public final boolean isPlaying(Player player) {
        return this.players.contains(player);
    }

    public final boolean isSpectator(Player player) {
        return this.spectators.contains(player);
    }

    /** Moves a member between playing and watching (e.g. eliminated players become spectators) */
    public final void setRole(Player player, MatchRole role) {
        if (!this.contains(player)) {
            return;
        }
        this.players.remove(player);
        this.spectators.remove(player);
        (role == MatchRole.PLAY ? this.players : this.spectators).add(player);
        this.changed();
    }

    /** @return players and spectators of this match only */
    public final Audience audience() {
        return this.audience;
    }

    public final void broadcast(Component message) {
        this.audience.sendMessage(message);
    }

    public final MatchTasks tasks() {
        return this.tasks;
    }

    // ---------------------------------------------------------------- worlds

    public final Set<World> worlds() {
        return Collections.unmodifiableSet(this.worlds);
    }

    /** Registers a world of this match: events in it belong to the match, it is unloaded on close */
    public final void addWorld(World world) {
        if (this.worlds.add(world)) {
            this.manager().indexWorld(world, this);
        }
    }

    /**
     * Unloads a world of the match before the match ends (e.g. a map swapped by a forcemap).
     * Nobody may be in it.
     */
    public final void removeWorld(World world) {
        if (this.worlds.remove(world)) {
            this.manager().unindexWorld(world);
            org.bukkit.Bukkit.unloadWorld(world, false);
        }
    }

    // ---------------------------------------------------------------- network

    /** Tells the network about a change (players, map, state); calls are bundled */
    public final void changed() {
        this.manager().publishSoon();
    }

    public final MatchInfo info() {
        Set<UUID> playing = new LinkedHashSet<>();
        this.players.forEach(player -> playing.add(player.getUniqueId()));
        this.arriving.forEach(player -> playing.add(player.getUniqueId()));
        Set<UUID> watching = new LinkedHashSet<>();
        this.spectators.forEach(player -> watching.add(player.getUniqueId()));
        CrimxAPI api = CrimxAPI.get();
        return new MatchInfo(this.id(), api.network().getCurrentServerName(), api.network().getCurrentTaskName(),
                this.variant(), this.mapName(), this.state, playing, watching, this.maxPlayers(), this.motd(), this.properties());
    }

    /** Sends everybody to a lobby and frees the worlds */
    public final void close() {
        this.manager().closeMatch(this);
    }

    // ---------------------------------------------------------------- used by the manager

    final Set<Player> arriving() {
        return this.arriving;
    }

    final void addMember(Player player, MatchRole role) {
        (role == MatchRole.PLAY ? this.players : this.spectators).add(player);
        this.emptySince = 0L;
    }

    final void removeMember(Player player) {
        this.players.remove(player);
        this.spectators.remove(player);
        this.arriving.remove(player);
        if (this.players.isEmpty() && this.spectators.isEmpty() && this.arriving.isEmpty()) {
            this.emptySince = System.currentTimeMillis();
        }
    }

    /** @return since when nobody is in the match, 0 while somebody is */
    final long emptySince() {
        return this.players.isEmpty() && this.spectators.isEmpty() && this.arriving.isEmpty() ? this.emptySince : 0L;
    }

    final void markClosed() {
        this.closed = true;
    }

    final void markLoaded() {
        if (this.state == MatchState.LOADING) {
            this.state = MatchState.WAITING;
        }
    }

    final CompletableFuture<Void> startLoading() {
        return this.load();
    }

    final boolean allowsRejoin(UUID uniqueId) {
        return this.canRejoin(uniqueId);
    }

    final void join(Player player, MatchRole role, boolean rejoin) {
        this.onJoin(player, role, rejoin);
    }

    final void quit(Player player) {
        this.onQuit(player);
    }

    final void close0() {
        this.onClose();
    }
}
