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
import java.util.List;
import java.util.Locale;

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
            SlimeWorld world = this.asp.readVanillaWorld(worldFolder, this.worldName(mapName), this.loader);
            this.asp.saveWorld(world);
            return true;
        });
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
