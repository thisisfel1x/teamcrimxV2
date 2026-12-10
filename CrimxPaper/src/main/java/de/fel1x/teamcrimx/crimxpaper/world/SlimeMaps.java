package de.fel1x.teamcrimx.crimxpaper.world;

import com.infernalsuite.asp.api.AdvancedSlimePaperAPI;
import com.infernalsuite.asp.api.loaders.SlimeLoader;
import com.infernalsuite.asp.api.world.SlimeWorld;
import com.infernalsuite.asp.api.world.SlimeWorldInstance;
import com.infernalsuite.asp.api.world.properties.SlimeProperties;
import com.infernalsuite.asp.api.world.properties.SlimePropertyMap;
import com.infernalsuite.asp.loaders.mongo.MongoLoader;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Game maps as slime worlds (AdvancedSlimePaper), stored in a GridFS bucket of the network
 * database. Every game server reaches every map without copying world folders around.
 * <p>
 * Game servers load maps read only: nothing is written back and every round starts with the
 * original map. Setup servers load them writable and {@link #save} them.
 * <p>
 * Only usable on AdvancedSlimePaper ({@link #isAvailable()}). Reading and writing block - call
 * those methods off the main thread; {@link #load} and {@link #snapshot} run on the main thread.
 */
public final class SlimeMaps {

    private final AdvancedSlimePaperAPI asp = AdvancedSlimePaperAPI.instance();
    private final SlimeLoader loader;
    private final String worldPrefix;

    /**
     * @param bucket      GridFS bucket of the game (e.g. {@code bedwars_maps})
     * @param worldPrefix prefix of the world names (e.g. {@code bw_})
     */
    public SlimeMaps(String bucket, String worldPrefix) {
        this.loader = new MongoLoader(CrimxAPI.get().getMongoDB().getClient(),
                CrimxAPI.get().getMongoDB().getNetworkDatabase().getName(), bucket);
        this.worldPrefix = worldPrefix;
    }

    /** @return {@code true} if the server is an AdvancedSlimePaper server */
    public static boolean isAvailable() {
        try {
            Class.forName("com.infernalsuite.asp.api.AdvancedSlimePaperAPI");
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    /**
     * @return name of the slime world of a map; world keys only allow a-z, 0-9, _ and -, so a map
     *         like "Müsli" gets the world {@code <prefix>muesli}
     */
    public static String worldName(String worldPrefix, String mapName) {
        String name = mapName.toLowerCase(Locale.ROOT)
                .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
                .replaceAll("[^a-z0-9_\\-]", "_");
        return worldPrefix + name;
    }

    public String worldName(String mapName) {
        return worldName(this.worldPrefix, mapName);
    }

    public boolean exists(String mapName) {
        return call(() -> this.loader.worldExists(this.worldName(mapName)));
    }

    public List<String> list() {
        return call(this.loader::listWorlds);
    }

    /**
     * Converts a normal world folder into a slime world and stores it (blocking).
     *
     * @return {@code false} if a map with this name exists already
     */
    public boolean importWorld(File worldFolder, String mapName) {
        return call(() -> {
            if (this.loader.worldExists(this.worldName(mapName))) {
                return false;
            }
            Path copy = null;
            File source = worldFolder;
            if (!new File(worldFolder, "level.dat").isFile()) {
                copy = classicCopy(worldFolder.getName());
                if (copy == null) {
                    throw new IllegalStateException(worldFolder + " is no world folder");
                }
                source = copy.toFile();
            }
            try {
                SlimeWorld world = this.asp.readVanillaWorld(source, this.worldName(mapName), this.loader);
                this.asp.saveWorld(world);
            } finally {
                if (copy != null) {
                    deleteTree(copy);
                }
            }
            return true;
        });
    }

    /**
     * @return whether {@link #importWorld} finds a world under this folder name: a classic world
     *         folder or a world Paper moved into the main world after loading it
     */
    public static boolean isImportable(String folderName) {
        return new File(new File(Bukkit.getWorldContainer(), folderName), "level.dat").isFile()
                || movedWorld(folderName) != null;
    }

    /*
     * Since 26.1 Paper moves every world it loads into the main world (world/dimensions/minecraft/<key>,
     * without level.dat), e.g. the waiting lobby on a setup server. ASP only reads the classic layout,
     * so region/ and entities/ are copied next to the level.dat of the main world. The world must be
     * saved before, and every chunk must have the version of that level.dat (convert old worlds first).
     */
    private static @Nullable Path classicCopy(String folderName) throws IOException {
        Path dimension = movedWorld(folderName);
        if (dimension == null) {
            return null;
        }
        Path levelDat = dimension.getParent().getParent().getParent().resolve("level.dat");
        Path copy = Files.createTempDirectory("slime-import-");
        Files.copy(levelDat, copy.resolve("level.dat"));
        for (String part : List.of("region", "entities")) {
            Path from = dimension.resolve(part);
            if (Files.isDirectory(from)) {
                Path to = Files.createDirectories(copy.resolve(part));
                try (Stream<Path> files = Files.list(from)) {
                    for (Path file : files.toList()) {
                        Files.copy(file, to.resolve(file.getFileName()));
                    }
                }
            }
        }
        return copy;
    }

    // world/dimensions/minecraft/<key> of a moved world, null if there is none
    private static @Nullable Path movedWorld(String folderName) {
        World loaded = Bukkit.getWorld(folderName);
        List<Path> candidates = new ArrayList<>();
        if (loaded != null) {
            candidates.add(loaded.getWorldPath());
        }
        if (!Bukkit.getWorlds().isEmpty()) {
            Path main = Bukkit.getWorlds().getFirst().getWorldPath();
            // the main world is world/ or world/dimensions/minecraft/overworld
            Path root = main.getFileName() != null && main.getFileName().toString().equals("overworld")
                    ? main.getParent().getParent().getParent() : main;
            candidates.add(root.resolve("dimensions").resolve("minecraft").resolve(folderName.toLowerCase(Locale.ROOT)));
        }
        for (Path candidate : candidates) {
            Path root = candidate.getParent() != null && candidate.getParent().getParent() != null
                    ? candidate.getParent().getParent().getParent() : null;
            if (Files.isDirectory(candidate.resolve("region")) && root != null && Files.isRegularFile(root.resolve("level.dat"))) {
                return candidate;
            }
        }
        return null;
    }

    private static void deleteTree(Path folder) throws IOException {
        try (Stream<Path> paths = Files.walk(folder)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    /**
     * Reads a map from the database (blocking).
     *
     * @param readOnly game servers read maps read only, setup servers writable
     */
    public SlimeWorld read(String mapName, boolean readOnly) {
        return call(() -> this.asp.readWorld(this.loader, this.worldName(mapName), readOnly, properties()));
    }

    /** Removes a map from the database (blocking); nothing happens if it does not exist */
    public void delete(String mapName) {
        call(() -> {
            if (this.loader.worldExists(this.worldName(mapName))) {
                this.loader.deleteWorld(this.worldName(mapName));
            }
            return null;
        });
    }

    /**
     * Loads a copy of a read map under another name (main thread). The copy is never saved, so
     * every match gets the original map; read the map once and copy it as often as needed.
     */
    public World loadCopy(SlimeWorld template, String worldName) {
        return this.asp.loadWorld(template.clone(worldName), true).getBukkitWorld();
    }

    /** Creates the Bukkit world of a read map (main thread) */
    public World load(SlimeWorld world) {
        return this.asp.loadWorld(world, true).getBukkitWorld();
    }

    /** @return the loaded world of a map, {@code null} if it is not loaded */
    public @Nullable World getLoaded(String mapName) {
        return Bukkit.getWorld(this.worldName(mapName));
    }

    /** @return {@code true} if the loaded world can be saved (loaded writable) */
    public boolean isWritable(World world) {
        SlimeWorldInstance instance = this.asp.getLoadedWorld(world.getName());
        return instance != null && !instance.isReadOnly();
    }

    /** Takes a copy of a loaded map that can be saved (main thread) */
    public SlimeWorld snapshot(World world) {
        SlimeWorldInstance instance = this.asp.getLoadedWorld(world.getName());
        if (instance == null) {
            throw new IllegalStateException(world.getName() + " is not a slime world");
        }
        return instance.getSerializableCopy();
    }

    /** Writes a map back to the database (blocking) */
    public void save(SlimeWorld world) {
        call(() -> {
            this.asp.saveWorld(world);
            return null;
        });
    }

    private interface IoCall<T> {
        T call() throws Exception;
    }

    // the slime API throws checked exceptions; callers run on the async executor and handle failures there
    private static <T> T call(IoCall<T> call) {
        try {
            return call.call();
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException(exception.getMessage(), exception);
        }
    }

    private static SlimePropertyMap properties() {
        SlimePropertyMap properties = new SlimePropertyMap();
        properties.setValue(SlimeProperties.DIFFICULTY, "normal");
        properties.setValue(SlimeProperties.ALLOW_MONSTERS, false);
        properties.setValue(SlimeProperties.ALLOW_ANIMALS, false);
        properties.setValue(SlimeProperties.PVP, true);
        return properties;
    }
}
