package de.fel1x.teamcrimx.mlgwars.maphandler;

import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.crimxpaper.world.SlimeMaps;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.enums.Size;
import de.fel1x.teamcrimx.mlgwars.objects.GameMap;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;

/**
 * Knows all maps of the server and their worlds; the matches pick and load their map themselves
 * ({@link de.fel1x.teamcrimx.mlgwars.MlgWarsMatch}).
 * <p>
 * Maps are stored in the {@code mlgwars_maps} collection, their worlds as slime worlds in the
 * GridFS bucket {@code mlgwars_worlds} (AdvancedSlimePaper). A game server reads every world once
 * and loads a copy per match, so each round starts with the original map.
 */
public final class MapManager {

    public static final String WORLD_BUCKET = "mlgwars_worlds";
    public static final String WORLD_PREFIX = "mlg_";

    /** Why a map cannot be forced */
    public enum ForceResult {
        /** the map is being loaded */
        SUCCESS,
        ALREADY_SELECTED,
        /** The map is for another team size than the server was started with */
        WRONG_TEAM_SIZE,
        /** The map has fewer slots than the current one (or than players in the match) */
        TOO_SMALL,
        /** The round is about to start or already running */
        TOO_LATE,
        /** The map is not set up completely */
        BROKEN,
        /** another map is being loaded right now */
        LOADING
    }

    private final MlgWars mlgWars;
    private final MapRepository repository = new MapRepository();
    private final SlimeMaps worlds = new SlimeMaps(WORLD_BUCKET, WORLD_PREFIX);
    private final List<GameMap> maps = new CopyOnWriteArrayList<>();
    /** worlds read once from the database; every match loads its own copy */
    private final Map<String, SlimeWorld> worldCache = new ConcurrentHashMap<>();
    private volatile boolean loaded;

    public MapManager(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    // ---------------------------------------------------------------- maps

    /**
     * Reads all maps once (blocking). Later calls return the maps known in memory.
     */
    public synchronized List<GameMap> loadMaps() {
        if (!this.loaded) {
            this.maps.addAll(this.repository.findAll());
            this.loaded = true;
        }
        return this.maps;
    }

    public List<GameMap> getMaps() {
        return this.maps;
    }

    public @Nullable GameMap getMap(String name) {
        return this.maps.stream().filter(map -> map.name().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    /**
     * @param team {@code true} for maps with teams of two or more players
     * @return all complete maps of the mode (blocking on the first call)
     */
    public List<GameMap> getPlayable(boolean team) {
        return this.loadMaps().stream()
                .filter(map -> map.missing().isEmpty())
                .filter(map -> (map.size().getTeamSize() > 1) == team)
                .toList();
    }

    /**
     * @return maps that could replace {@code selected} in a map vote: complete, same team size and
     * not smaller (unless {@code forcemap.allow-smaller-maps})
     */
    public List<GameMap> getVoteCandidates(GameMap selected) {
        boolean allowSmaller = this.mlgWars.getConfig().getBoolean("forcemap.allow-smaller-maps", false);
        return this.maps.stream()
                .filter(map -> map.missing().isEmpty())
                .filter(map -> map.size().getTeamSize() == selected.size().getTeamSize())
                .filter(map -> allowSmaller || map.size().getSize() >= selected.size().getSize())
                .toList();
    }

    /**
     * Reads the world of a map from the database, once per server (blocking).
     */
    public SlimeWorld readWorld(GameMap map) {
        return this.worldCache.computeIfAbsent(map.name().toLowerCase(Locale.ROOT), key -> this.worlds.read(map.name(), true));
    }

    public SlimeMaps getWorlds() {
        return this.worlds;
    }

    /** Game rules of a map world */
    public static void prepareWorld(World world, Location spectator) {
        world.setAutoSave(false);
        world.setSpawnLocation(spectator);
        world.setDifficulty(Difficulty.NORMAL);
        world.setGameRule(GameRules.MOB_DROPS, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setStorm(false);
        world.setThundering(false);
        world.setTime(1200);
        world.getEntities().stream().filter(entity -> !(entity instanceof Player)).forEach(org.bukkit.entity.Entity::remove);
    }

    // ---------------------------------------------------------------- setup

    /**
     * Converts a world folder of the server into a slime world and creates the map (blocking).
     *
     * @return {@code false} if the map exists already
     */
    public boolean importMap(File worldFolder, String name, Size size) {
        if (this.getMap(name) != null || !this.worlds.importWorld(worldFolder, name)) {
            return false;
        }
        this.loadMaps();
        GameMap map = new GameMap(name, "Unbekannt", size, Map.of());
        this.repository.save(map);
        this.maps.add(map);
        return true;
    }

    /**
     * Imports the maps of the old version ({@code plugins/MlgWars/maps/*.yml} plus their world
     * folders in the server directory) - positions, size and builder are taken over (blocking).
     *
     * @return one line per map describing the result
     */
    public List<String> migrateLegacyMaps() {
        List<String> results = new ArrayList<>();
        this.loadMaps();
        File[] files = new File(this.mlgWars.getDataFolder(), "maps").listFiles((dir, file) -> file.endsWith(".yml"));
        if (files == null || files.length == 0) {
            results.add("Keine alten Maps in plugins/MlgWars/maps gefunden");
            return results;
        }
        for (File file : files) {
            FileConfiguration config = YamlConfiguration.loadConfiguration(file);
            String name = config.getString("name", file.getName().replace(".yml", ""));
            Size size = Size.byName(config.getString("size"));
            String worldName = config.getString("spectator.World");
            if (size == null || worldName == null) {
                results.add(name + ": keine gültige Größe oder kein Spectator-Spawn");
                continue;
            }
            if (this.getMap(name) != null) {
                results.add(name + ": existiert bereits");
                continue;
            }
            File worldFolder = new File(Bukkit.getWorldContainer(), worldName);
            if (!worldFolder.isDirectory()) {
                results.add(name + ": Weltordner " + worldName + " fehlt");
                continue;
            }

            Map<String, Position> positions = new HashMap<>();
            List<String> keys = new ArrayList<>(GameMap.REGION_KEYS);
            for (int i = 1; i <= size.getMaxTeams(); i++) {
                keys.add(String.valueOf(i));
            }
            for (String key : keys) {
                if (config.isSet(key + ".X")) {
                    positions.put(key, new Position(config.getDouble(key + ".X"), config.getDouble(key + ".Y"),
                            config.getDouble(key + ".Z"), (float) config.getDouble(key + ".Yaw"), (float) config.getDouble(key + ".Pitch")));
                }
            }
            try {
                if (!this.worlds.importWorld(worldFolder, name)) {
                    results.add(name + ": Welt existiert bereits in der Datenbank");
                    continue;
                }
                GameMap map = new GameMap(name, config.getString("builder", "Unbekannt"), size, positions);
                this.repository.save(map);
                this.maps.add(map);
                results.add(name + ": importiert" + (map.missing().isEmpty() ? "" : ", es fehlt " + String.join(", ", map.missing())));
            } catch (RuntimeException exception) {
                this.mlgWars.getLogger().log(Level.SEVERE, "Migration of map " + name + " failed", exception);
                results.add(name + ": Fehler beim Import, siehe Konsole");
            }
        }
        return results;
    }

    /**
     * Stores a position of a map. The location must be in the world of the map.
     *
     * @return {@code false} if the player is not in the world of the map
     */
    public boolean setPosition(GameMap map, String key, Location location) {
        if (!location.getWorld().getName().equals(this.worlds.worldName(map.name()))) {
            return false;
        }
        Position position = Position.of(location);
        this.replace(map.withPosition(key, position));
        CrimxAPI.get().async(() -> this.repository.setPosition(map.name(), key, position));
        return true;
    }

    public void setBuilder(GameMap map, String builder) {
        this.replace(map.withBuilder(builder));
        CrimxAPI.get().async(() -> this.repository.setBuilder(map.name(), builder));
    }

    private void replace(GameMap map) {
        this.maps.replaceAll(existing -> existing.name().equals(map.name()) ? map : existing);
    }
}
