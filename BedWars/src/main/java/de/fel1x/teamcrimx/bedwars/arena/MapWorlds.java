package de.fel1x.teamcrimx.bedwars.arena;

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

import java.io.File;
import java.util.List;
import java.util.Locale;

/**
 * BedWars maps as slime worlds (AdvancedSlimePaper). The worlds are stored in MongoDB GridFS,
 * so every game server reaches every map without copying world folders around.
 * <p>
 * Game servers load maps read only: nothing is ever written back and a new round always starts
 * with the original map. The setup server loads them writable.
 * Reading and writing worlds blocks - call these methods off the main thread, except
 * {@link #load} which has to run on the main thread.
 */
public final class MapWorlds {

    public static final String BUCKET = "bedwars_maps";

    private final AdvancedSlimePaperAPI asp = AdvancedSlimePaperAPI.instance();
    private final SlimeLoader loader;

    public MapWorlds() {
        // same database as all other network data
        this.loader = new MongoLoader(CrimxAPI.get().getMongoDB().getClient(),
                CrimxAPI.get().getMongoDB().getNetworkDatabase().getName(), BUCKET);
    }

    /** @return name of the slime world of a map */
    public static String worldName(String mapName) {
        return "bw_" + mapName.toLowerCase(Locale.ROOT);
    }

    public boolean exists(String mapName) {
        return call(() -> this.loader.worldExists(worldName(mapName)));
    }

    public List<String> list() {
        return call(this.loader::listWorlds);
    }

    /**
     * Converts a normal world folder into a slime world and stores it in the database (blocking).
     */
    public SlimeWorld importWorld(File worldFolder, String mapName) {
        return call(() -> {
            SlimeWorld world = this.asp.readVanillaWorld(worldFolder, worldName(mapName), this.loader);
            this.asp.saveWorld(world);
            return world;
        });
    }

    /**
     * Reads a map from the database (blocking).
     *
     * @param readOnly game servers read maps read only, the setup server writable
     */
    public SlimeWorld read(String mapName, boolean readOnly) {
        return call(() -> this.asp.readWorld(this.loader, worldName(mapName), readOnly, properties()));
    }

    /**
     * Creates the Bukkit world of a read map (main thread).
     */
    public World load(SlimeWorld world) {
        SlimeWorldInstance instance = this.asp.loadWorld(world, true);
        return instance.getBukkitWorld();
    }

    /**
     * Takes a copy of a loaded map that can be saved (main thread) - used by the setup server.
     */
    public SlimeWorld snapshot(World world) {
        SlimeWorldInstance instance = this.asp.getLoadedWorld(world.getName());
        if (instance == null) {
            throw new IllegalStateException(world.getName() + " is not a slime world");
        }
        return instance.getSerializableCopy();
    }

    /**
     * Writes a map back to the database (blocking).
     */
    public void save(SlimeWorld world) {
        call(() -> {
            this.asp.saveWorld(world);
            return null;
        });
    }

    public boolean isLoaded(String mapName) {
        return Bukkit.getWorld(worldName(mapName)) != null;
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
