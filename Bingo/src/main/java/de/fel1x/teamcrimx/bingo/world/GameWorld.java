package de.fel1x.teamcrimx.bingo.world;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * The world one match is played in. Every match creates its own world, generates the area inside
 * the world border before the round can start (nobody waits for chunks during the round) and
 * deletes the folder again once the match is over.
 * <p>
 * Generating is expensive, so the {@link WorldGenerationQueue} runs one generation at a time.
 */
public final class GameWorld {

    /** marker files of worlds whose folder still has to be deleted (survives a crash) */
    private static final String MARKER_FOLDER = "generated-worlds";

    private final Plugin plugin;
    private final String worldName;
    private final int radius;
    private final int biomeScale;
    private final int parallelChunks;
    private final Consumer<World> onCreated;
    private @Nullable World world;
    private @Nullable BukkitTask generation;
    private @Nullable CompletableFuture<Void> result;
    private volatile int progress;
    private boolean discarded;

    /**
     * @param onCreated called on the main thread right after the world exists, before its chunks are generated
     */
    public GameWorld(Plugin plugin, ConfigurationSection config, String worldName, Consumer<World> onCreated) {
        this.plugin = plugin;
        this.worldName = worldName;
        this.radius = Math.max(64, config.getInt("radius", 400));
        this.biomeScale = config.getInt("biome-scale", 4);
        this.parallelChunks = Math.max(1, config.getInt("parallel-chunks", 16));
        this.onCreated = onCreated;
    }

    public @Nullable World getWorld() {
        return this.world;
    }

    /** @return generated chunks in percent (0 - 100) */
    public int getProgress() {
        return this.progress;
    }

    public int getRadius() {
        return this.radius;
    }

    /**
     * Creates the world and generates every chunk inside the border. Main thread only.
     *
     * @return completes on the main thread once all chunks exist
     */
    public CompletableFuture<World> createAndPregenerate() {
        if (this.discarded) {
            return CompletableFuture.failedFuture(new CancellationException("World " + this.worldName + " was discarded"));
        }
        World created = new WorldCreator(this.worldName)
                .type(WorldType.NORMAL)
                .biomeProvider(new ScaledBiomeProvider(this.biomeScale))
                .generateStructures(true)
                .createWorld();
        if (created == null) {
            return CompletableFuture.failedFuture(new IllegalStateException("Could not create world " + this.worldName));
        }
        this.world = created;
        this.rememberFolder(created);
        this.prepare(created);
        this.onCreated.accept(created);
        return this.pregenerate(created).thenApply(ignored -> created);
    }

    private void prepare(World world) {
        world.setDifficulty(Difficulty.NORMAL);
        world.setTime(1000);
        world.setStorm(false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setSpawnLocation(0, world.getHighestBlockYAt(0, 0) + 1, 0);
        world.getWorldBorder().setCenter(0.5, 0.5);
        world.getWorldBorder().setSize(this.radius * 2.0);
    }

    // generates in a spiral from the middle outwards, a limited number of chunks at the same time.
    // Requests are issued from the main thread, the generation itself runs on Paper's worker threads
    private CompletableFuture<Void> pregenerate(World world) {
        int chunkRadius = (this.radius >> 4) + 1;
        List<int[]> chunks = new ArrayList<>();
        for (int x = -chunkRadius; x <= chunkRadius; x++) {
            for (int z = -chunkRadius; z <= chunkRadius; z++) {
                chunks.add(new int[]{x, z});
            }
        }
        chunks.sort(Comparator.comparingInt(chunk -> chunk[0] * chunk[0] + chunk[1] * chunk[1]));
        int total = chunks.size();
        AtomicInteger requested = new AtomicInteger();
        AtomicInteger inFlight = new AtomicInteger();
        AtomicInteger done = new AtomicInteger();
        CompletableFuture<Void> future = new CompletableFuture<>();
        this.result = future;
        long start = System.currentTimeMillis();
        this.plugin.getLogger().info("Generating " + total + " chunks of " + this.worldName + "...");
        // runs from the next tick on, after the task is stored
        this.generation = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
            while (inFlight.get() < this.parallelChunks && requested.get() < total) {
                int[] chunk = chunks.get(requested.getAndIncrement());
                inFlight.incrementAndGet();
                world.getChunkAtAsync(chunk[0], chunk[1], true).whenComplete((loaded, throwable) -> {
                    inFlight.decrementAndGet();
                    this.progress = done.incrementAndGet() * 100 / total;
                });
            }
            if (done.get() >= total && this.generation != null) {
                this.generation.cancel();
                this.generation = null;
                this.plugin.getLogger().info("World " + this.worldName + " generated in "
                        + (System.currentTimeMillis() - start) / 1000 + "s");
                future.complete(null);
            }
        }, 1L, 1L);
        return future;
    }

    /**
     * Stops a running generation, unloads the world once nobody is in it any more and deletes its
     * folder. Safe to call more than once and before the world exists.
     */
    public void discard() {
        if (this.discarded) {
            return;
        }
        this.discarded = true;
        if (this.generation != null) {
            this.generation.cancel();
            this.generation = null;
        }
        if (this.result != null && !this.result.isDone()) {
            this.result.completeExceptionally(new CancellationException("World " + this.worldName + " was discarded"));
        }
        World created = this.world;
        if (created == null) {
            return;
        }
        UUID worldId = created.getUID();
        Path folder = created.getWorldFolder().toPath();
        Path marker = this.marker();
        AtomicInteger attempts = new AtomicInteger();
        // the players are moved out after the match closed, so the world is unloaded a bit later
        Bukkit.getScheduler().runTaskTimer(this.plugin, task -> {
            World loaded = Bukkit.getWorld(worldId);
            if (loaded != null && (!loaded.getPlayers().isEmpty() || !Bukkit.unloadWorld(loaded, false))) {
                if (attempts.incrementAndGet() >= 60) {
                    task.cancel();
                    this.plugin.getLogger().warning("World " + this.worldName + " could not be unloaded, its folder is deleted on the next start");
                }
                return;
            }
            task.cancel();
            Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
                if (deleteFolder(this.plugin, folder)) {
                    try {
                        Files.deleteIfExists(marker);
                    } catch (IOException exception) {
                        this.plugin.getLogger().log(Level.WARNING, "Could not delete the marker of " + this.worldName, exception);
                    }
                }
            });
        }, 20L, 20L);
    }

    // ---------------------------------------------------------------- folders

    // The folder layout of worlds changed with Minecraft 26.x, so the folder is remembered instead of guessed
    private void rememberFolder(World world) {
        try {
            Path marker = this.marker();
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, world.getWorldFolder().getAbsolutePath());
        } catch (IOException exception) {
            this.plugin.getLogger().log(Level.WARNING, "Could not remember the folder of " + this.worldName, exception);
        }
    }

    private Path marker() {
        return this.plugin.getDataFolder().toPath().resolve(MARKER_FOLDER).resolve(this.worldName);
    }

    /**
     * Deletes the folders of worlds left over by a crash or a server stop during a match. Call
     * once on start, before any world is created.
     */
    public static void deleteLeftovers(Plugin plugin) {
        Path markers = plugin.getDataFolder().toPath().resolve(MARKER_FOLDER);
        if (!Files.isDirectory(markers)) {
            return;
        }
        try (Stream<Path> files = Files.list(markers)) {
            for (Path marker : files.toList()) {
                Path folder = Path.of(Files.readString(marker).trim());
                if (deleteFolder(plugin, folder)) {
                    Files.deleteIfExists(marker);
                }
            }
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not delete old game worlds", exception);
        }
    }

    private static boolean deleteFolder(Plugin plugin, Path folder) {
        if (!Files.isDirectory(folder)) {
            return true;
        }
        try (Stream<Path> files = Files.walk(folder)) {
            files.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
            return !Files.exists(folder);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not delete the world folder " + folder, exception);
            return false;
        }
    }

    // ---------------------------------------------------------------- spawns

    /**
     * @return one spawn per team on a circle around the middle of the map, on solid ground
     */
    public List<Location> createTeamSpawns(int teams) {
        World world = this.world;
        List<Location> spawns = new ArrayList<>();
        if (world == null) {
            return spawns;
        }

        double circle = Math.min(Math.max(24, teams * 8), this.radius / 2.0);
        double offset = Math.random() * Math.PI * 2;
        for (int i = 0; i < teams; i++) {
            double angle = offset + 2 * Math.PI * i / teams;
            int x = (int) Math.round(Math.cos(angle) * circle);
            int z = (int) Math.round(Math.sin(angle) * circle);
            spawns.add(this.findSafeSpot(world, x, z));
        }
        return spawns;
    }

    // searches around the point for dry land; on open water a small platform is placed
    private Location findSafeSpot(World world, int x, int z) {
        for (int distance = 0; distance <= 24; distance += 4) {
            for (int dx = -distance; dx <= distance; dx += 4) {
                for (int dz = -distance; dz <= distance; dz += 4) {
                    Block ground = world.getHighestBlockAt(x + dx, z + dz);
                    if (ground.getType().isSolid() && !ground.isLiquid() && ground.getType() != Material.CACTUS) {
                        return ground.getLocation().add(0.5, 1, 0.5);
                    }
                }
            }
        }

        Block surface = world.getHighestBlockAt(x, z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                surface.getRelative(dx, 0, dz).setType(Material.OAK_PLANKS);
            }
        }
        return surface.getLocation().add(0.5, 1, 0.5);
    }

    /**
     * @return name of the biome in the middle of the map, e.g. "Dark Forest"
     */
    public String getCenterBiomeName() {
        World world = this.world;
        if (world == null) {
            return "Unbekannt";
        }
        String key = world.getBiome(0, world.getHighestBlockYAt(0, 0), 0).getKey().getKey();
        StringBuilder name = new StringBuilder();
        for (String part : key.split("_")) {
            if (!name.isEmpty()) {
                name.append(' ');
            }
            name.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return name.toString();
    }
}
