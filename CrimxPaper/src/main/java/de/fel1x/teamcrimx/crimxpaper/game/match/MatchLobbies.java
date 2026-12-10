package de.fel1x.teamcrimx.crimxpaper.game.match;

import de.fel1x.teamcrimx.crimxpaper.npc.Npc;
import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxpaper.game.WaitingLobby;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.world.SlimeMaps;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * Waiting lobbies of a match game: every match gets its own copy of the lobby world, so players of
 * different matches never see each other's particles, items or blocks.
 * <p>
 * The lobby world is stored as slime world {@code lobby} in a GridFS bucket of the game. If it is
 * missing, it is imported from the world folder the lobby spawn was set in ({@code spawns.yml} of
 * the {@link WaitingLobby}), so the existing setup keeps working. After changing the lobby world on
 * a setup server it is imported again with {@code /match lobby import}.
 */
public final class MatchLobbies {

    private static final String TEMPLATE = "lobby";
    /** the ranking of the NPCs is refreshed at most this often */
    private static final long TOP_PLAYERS_MILLIS = 5 * 60_000L;

    private final Plugin plugin;
    private final WaitingLobby waitingLobby;
    private final SlimeMaps worlds;
    private volatile @Nullable SlimeWorld template;
    private volatile @Nullable List<WaitingLobby.TopPlayer> topPlayers;
    private volatile long topPlayersAt;

    /**
     * @param bucket GridFS bucket of the lobby world, e.g. {@code bedwars_lobby}
     */
    public MatchLobbies(Plugin plugin, WaitingLobby waitingLobby, String bucket) {
        this.plugin = plugin;
        this.waitingLobby = waitingLobby;
        this.worlds = new SlimeMaps(bucket, bucket + "_");
    }

    /**
     * Creates the waiting lobby of a match and registers its world with the match.
     *
     * @return completes on the main thread
     */
    public CompletableFuture<MatchLobby> create(GameMatch match) {
        CompletableFuture<MatchLobby> future = new CompletableFuture<>();
        CrimxAPI.get().async(() -> {
            SlimeWorld world = this.template();
            List<WaitingLobby.TopPlayer> top = this.topPlayers();
            return new Prepared(world, top);
        }).whenComplete((prepared, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                future.completeExceptionally(throwable);
                return;
            }
            if (match.isClosed()) {
                future.completeExceptionally(new IllegalStateException("Match " + match.id() + " closed while loading"));
                return;
            }
            try {
                World world = this.worlds.loadCopy(prepared.world(), worldName(match, "lobby"));
                Location spawn = this.waitingLobby.getPosition("lobby", world);
                if (spawn == null) {
                    spawn = world.getSpawnLocation();
                }
                WaitingLobby.prepareWorld(world, spawn);
                world.setAutoSave(false);
                match.addWorld(world);
                List<Npc> npcs = this.waitingLobby.spawnTopPlayers(prepared.top(), world);
                future.complete(new MatchLobby(world, spawn, npcs));
            } catch (RuntimeException exception) {
                future.completeExceptionally(exception);
            }
        }));
        return future;
    }

    /**
     * Imports the lobby world folder again, replacing the stored lobby (blocking). The world is
     * saved first if it is loaded.
     *
     * @return {@code false} if the lobby spawn was never set or its folder is missing
     */
    public boolean importFolder() {
        String folderName = this.waitingLobby.getWorldName();
        if (folderName == null) {
            return false;
        }
        // on a setup server Paper has moved the loaded lobby world, SlimeMaps finds it there
        if (!SlimeMaps.isImportable(folderName)) {
            return false;
        }
        File folder = new File(Bukkit.getWorldContainer(), folderName);
        this.worlds.delete(TEMPLATE);
        boolean imported = this.worlds.importWorld(folder, TEMPLATE);
        this.template = null;
        return imported;
    }

    /** @return name of the lobby world folder from {@code spawns.yml}, {@code null} if not set up */
    public @Nullable String lobbyWorldName() {
        return this.waitingLobby.getWorldName();
    }

    /** @return the name of a world of a match, e.g. {@code bedwars-12_lobby} */
    public static String worldName(GameMatch match, String suffix) {
        return match.id().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]", "_") + "_" + suffix;
    }

    // blocking
    private SlimeWorld template() {
        SlimeWorld world = this.template;
        if (world != null) {
            return world;
        }
        synchronized (this) {
            if (this.template != null) {
                return this.template;
            }
            if (!this.worlds.exists(TEMPLATE)) {
                this.plugin.getLogger().info("Importing the waiting lobby into the database");
                if (!this.importFolder()) {
                    throw new IllegalStateException("The waiting lobby is not set up (lobby spawn and its world folder)");
                }
            }
            world = this.worlds.read(TEMPLATE, true);
            this.template = world;
            return world;
        }
    }

    // blocking; the NPCs show a slightly old ranking instead of asking the database for every match
    private List<WaitingLobby.TopPlayer> topPlayers() {
        List<WaitingLobby.TopPlayer> top = this.topPlayers;
        if (top != null && System.currentTimeMillis() - this.topPlayersAt < TOP_PLAYERS_MILLIS) {
            return top;
        }
        try {
            top = this.waitingLobby.loadTopPlayers();
        } catch (RuntimeException exception) {
            this.plugin.getLogger().log(Level.WARNING, "Top players could not be loaded", exception);
            return top != null ? top : List.of();
        }
        this.topPlayers = top;
        this.topPlayersAt = System.currentTimeMillis();
        return top;
    }

    private record Prepared(SlimeWorld world, List<WaitingLobby.TopPlayer> top) {
    }

    /**
     * The waiting lobby of one match. The world is unloaded with the match; {@link #close()} removes
     * the NPCs, which are not part of the world.
     */
    public record MatchLobby(World world, Location spawn, List<Npc> npcs) {

        public Location spawn() {
            return this.spawn.clone();
        }

        public void close() {
            this.npcs.forEach(Npc::remove);
        }
    }
}
