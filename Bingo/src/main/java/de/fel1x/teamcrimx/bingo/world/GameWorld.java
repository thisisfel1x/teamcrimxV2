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
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * The world a round is played in. A new world is created on every server start (the old one is
 * deleted) and the area inside the world border is generated before anybody can join, so nobody
 * waits for chunks during the round.
 */
public final class GameWorld {

    private final Plugin plugin;
    private final String worldName;
    private final int radius;
    private final int biomeScale;
    private final int parallelChunks;

    private @Nullable World world;
    private volatile int progress;

    public GameWorld(Plugin plugin, ConfigurationSection config) {
        this.plugin = plugin;
        this.worldName = config.getString("name", "bingo");
        this.radius = Math.max(64, config.getInt("radius", 400));
        this.biomeScale = config.getInt("biome-scale", 4);
        this.parallelChunks = Math.max(1, config.getInt("parallel-chunks", 16));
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
     * Creates the world and generates every chunk inside the border.
     *
     * @return completes on the main thread once all chunks exist
     */
    public CompletableFuture<World> createAndPregenerate() {
        this.deleteOldWorld();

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
        CompletableFuture<Void> result = new CompletableFuture<>();
        long start = System.currentTimeMillis();
        this.plugin.getLogger().info("Generating " + total + " chunks...");

        Bukkit.getScheduler().runTaskTimer(this.plugin, task -> {
            while (inFlight.get() < this.parallelChunks && requested.get() < total) {
                int[] chunk = chunks.get(requested.getAndIncrement());
                inFlight.incrementAndGet();
                world.getChunkAtAsync(chunk[0], chunk[1], true).whenComplete((loaded, throwable) -> {
                    inFlight.decrementAndGet();
                    int finished = done.incrementAndGet();
                    int percent = finished * 100 / total;
                    if (percent / 10 != this.progress / 10) {
                        this.plugin.getLogger().info("World generation " + percent + "%");
                    }
                    this.progress = percent;
                });
            }
            if (done.get() >= total) {
                task.cancel();
                this.plugin.getLogger().info("World generated in " + (System.currentTimeMillis() - start) / 1000 + "s");
                result.complete(null);
            }
        }, 1L, 1L);
        return result;
    }

    // The folder layout of worlds changed with Minecraft 26.x, so the folder of the last world is
    // remembered instead of guessed
    private void deleteOldWorld() {
        World loaded = Bukkit.getWorld(this.worldName);
        if (loaded != null) {
            Bukkit.unloadWorld(loaded, false);
        }
        Path marker = this.plugin.getDataFolder().toPath().resolve(".last-world");
        try {
            if (Files.exists(marker)) {
                Path folder = Path.of(Files.readString(marker).trim());
                if (Files.isDirectory(folder)) {
                    try (Stream<Path> files = Files.walk(folder)) {
                        files.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
                    }
                }
            }
        } catch (IOException exception) {
            this.plugin.getLogger().log(Level.WARNING, "Could not delete the old world", exception);
        }
    }

    private void rememberFolder(World world) {
        try {
            Files.createDirectories(this.plugin.getDataFolder().toPath());
            Files.writeString(this.plugin.getDataFolder().toPath().resolve(".last-world"),
                    world.getWorldFolder().getAbsolutePath());
        } catch (IOException exception) {
            this.plugin.getLogger().log(Level.WARNING, "Could not remember the world folder", exception);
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
