package de.fel1x.teamcrimx.mlgwars.maphandler;

import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.Cuboid;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.crimxpaper.world.SlimeMaps;
import de.fel1x.teamcrimx.mlgwars.Data;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.enums.Size;
import de.fel1x.teamcrimx.mlgwars.enums.Spawns;
import de.fel1x.teamcrimx.mlgwars.objects.GameMap;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.objects.MlgWarsTeam;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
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
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Knows all maps and loads the selected one: world, spawns, regions and the teams of the round.
 * <p>
 * Maps are stored in the {@code mlgwars_maps} collection, their worlds as slime worlds in the
 * GridFS bucket {@code mlgwars_worlds} (AdvancedSlimePaper). Game servers load them read only,
 * so a round always starts with the original map and nothing has to be copied.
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
        /** The map has fewer slots than the current one (or than players online) */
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
    private @Nullable GameMap selectedMap;
    private @Nullable World selectedWorld;
    private boolean initializing = true;
    private boolean loading;

    public MapManager(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    // ---------------------------------------------------------------- startup

    /**
     * Reads all maps and loads a random one. If the lobby requested a mode for this service
     * (start property {@code team}), only maps of that mode are considered.
     *
     * @param done called on the main thread with {@code true} if a map was loaded
     */
    public void initialize(Consumer<Boolean> done) {
        CrimxAPI.get().async(this.repository::findAll).whenComplete((maps, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                this.mlgWars.getLogger().log(Level.SEVERE, "Maps could not be read", throwable);
                this.initializing = false;
                done.accept(false);
                return;
            }
            this.maps.addAll(maps);
            List<GameMap> candidates = new ArrayList<>(maps.stream().filter(map -> map.missing().isEmpty()).toList());
            if (CrimxAPI.get().network().getStartProperties().get("team") instanceof Boolean team) {
                candidates.removeIf(map -> (map.size().getTeamSize() > 1) != team);
            }
            this.loadFirst(candidates, loaded -> {
                this.initializing = false;
                done.accept(loaded);
            });
        }));
    }

    // a broken map must not take the whole server down - try the next one
    private void loadFirst(List<GameMap> candidates, Consumer<Boolean> done) {
        if (candidates.isEmpty()) {
            done.accept(false);
            return;
        }
        GameMap map = candidates.remove(ThreadLocalRandom.current().nextInt(candidates.size()));
        this.load(map, loaded -> {
            if (loaded) {
                done.accept(true);
            } else {
                this.loadFirst(candidates, done);
            }
        });
    }

    /** @return {@code true} until the maps were read and the first map was loaded (or none was found) */
    public boolean isInitializing() {
        return this.initializing;
    }

    /** @return {@code true} while a map is loading */
    public boolean isLoading() {
        return this.loading;
    }

    public List<GameMap> getMaps() {
        return this.maps;
    }

    public @Nullable GameMap getSelectedMap() {
        return this.selectedMap;
    }

    public @Nullable GameMap getMap(String name) {
        return this.maps.stream().filter(map -> map.name().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    public SlimeMaps getWorlds() {
        return this.worlds;
    }

    // ---------------------------------------------------------------- forcemap

    /**
     * Checks whether a map may replace the current one. Nobody is ever kicked for a map change:
     * a map with fewer slots is refused unless {@code forcemap.allow-smaller-maps} is enabled
     * and everybody who is online still fits.
     */
    public ForceResult canForce(GameMap map) {
        return this.canForce(map, false);
    }

    /**
     * @param ignoreCountdown {@code true} for the map vote, which ends when the countdown may already be short
     */
    private ForceResult canForce(GameMap map, boolean ignoreCountdown) {
        if (!this.mlgWars.getGamestateHandler().isLobbyPhase() || (!ignoreCountdown && this.mlgWars.getLobbyCountdown() <= 10)) {
            return ForceResult.TOO_LATE;
        }
        if (this.loading) {
            return ForceResult.LOADING;
        }
        if (!map.missing().isEmpty()) {
            return ForceResult.BROKEN;
        }
        if (this.selectedMap == null) {
            return ForceResult.SUCCESS;
        }
        if (map.name().equalsIgnoreCase(this.selectedMap.name())) {
            return ForceResult.ALREADY_SELECTED;
        }
        if (map.size().getTeamSize() != this.selectedMap.size().getTeamSize()) {
            return ForceResult.WRONG_TEAM_SIZE;
        }

        boolean allowSmaller = this.mlgWars.getConfig().getBoolean("forcemap.allow-smaller-maps", false);
        boolean smaller = map.size().getSize() < this.selectedMap.size().getSize();
        if ((smaller && !allowSmaller) || map.size().getSize() < Bukkit.getOnlinePlayers().size()) {
            return ForceResult.TOO_SMALL;
        }
        return ForceResult.SUCCESS;
    }

    /**
     * Starts loading another map. Players keep their team if it still exists on the new map.
     *
     * @return {@link ForceResult#SUCCESS} if the map is being loaded
     */
    public ForceResult force(GameMap map) {
        ForceResult result = this.canForce(map);
        if (result != ForceResult.SUCCESS) {
            return result;
        }
        this.mlgWars.cancelMapVote();
        this.load(map, loaded -> {
            if (loaded) {
                Bukkit.broadcast(Messages.info(Prefix.MLGWARS, "Die Map wurde zu ", Messages.hl(map.name()),
                        Messages.text(" (" + map.size().getName() + ")", NamedTextColor.DARK_GRAY), " geändert"));
            } else {
                // the old map stays loaded, the server remains playable
                Bukkit.broadcast(Messages.error(Prefix.MLGWARS, "Die Map ", Messages.hl(map.name()), " konnte nicht geladen werden"));
            }
        });
        return ForceResult.SUCCESS;
    }

    /**
     * Loads the winner of the map vote; the vote itself already told everybody which map is played.
     */
    public void forceVoted(GameMap map) {
        if (this.canForce(map, true) != ForceResult.SUCCESS) {
            return;
        }
        this.load(map, loaded -> {
            if (!loaded) {
                Bukkit.broadcast(Messages.error(Prefix.MLGWARS, "Die Map ", Messages.hl(map.name()), " konnte nicht geladen werden"));
            }
        });
    }

    /**
     * @return maps that could replace the current one in a map vote: complete, same team size and
     * not smaller (unless {@code forcemap.allow-smaller-maps})
     */
    public List<GameMap> getVoteCandidates() {
        GameMap selected = this.selectedMap;
        if (selected == null) {
            return List.of();
        }
        boolean allowSmaller = this.mlgWars.getConfig().getBoolean("forcemap.allow-smaller-maps", false);
        return this.maps.stream()
                .filter(map -> map.missing().isEmpty())
                .filter(map -> map.size().getTeamSize() == selected.size().getTeamSize())
                .filter(map -> allowSmaller || map.size().getSize() >= selected.size().getSize())
                .toList();
    }

    // ---------------------------------------------------------------- loading

    /**
     * Reads the world of a map (asynchronously) and applies the map on the main thread.
     *
     * @param done called on the main thread with {@code false} if the map could not be loaded -
     *             the current map stays untouched then
     */
    private void load(GameMap map, Consumer<Boolean> done) {
        this.loading = true;
        boolean alreadyLoaded = this.worlds.getLoaded(map.name()) != null;
        CrimxAPI.get().async(() -> alreadyLoaded ? null : this.worlds.read(map.name(), true))
                .whenComplete((slimeWorld, throwable) -> Tasks.sync(() -> {
                    this.loading = false;
                    if (throwable != null) {
                        this.mlgWars.getLogger().log(Level.WARNING, "World of map " + map.name() + " could not be read", throwable);
                        done.accept(false);
                        return;
                    }
                    World world = slimeWorld != null ? this.worlds.load(slimeWorld) : this.worlds.getLoaded(map.name());
                    done.accept(world != null && this.apply(map, world));
                }));
    }

    private boolean apply(GameMap map, World world) {
        // read everything first, apply afterwards - a broken map never leaves a half loaded state
        Map<String, Location> locations = new HashMap<>();
        for (Map.Entry<String, Position> entry : map.positions().entrySet()) {
            locations.put(entry.getKey(), entry.getValue().toLocation(world));
        }
        if (!map.missing().isEmpty()) {
            this.mlgWars.getLogger().warning("Map " + map.name() + " cannot be loaded, missing: " + String.join(", ", map.missing()));
            return false;
        }

        Data data = this.mlgWars.getData();
        Spawns.SPECTATOR.setLocation(locations.get("spectator"));
        Spawns.LOC_1.setLocation(locations.get("loc1"));
        Spawns.LOC_2.setLocation(locations.get("loc2"));
        Spawns.MIDDLE_1.setLocation(locations.get("middle1"));
        Spawns.MIDDLE_2.setLocation(locations.get("middle2"));
        data.setMapRegion(new Cuboid(locations.get("loc1"), locations.get("loc2")));
        data.setMiddleRegion(new Cuboid(locations.get("middle1"), locations.get("middle2")));
        data.getPlayerSpawns().clear();
        for (int i = 1; i <= map.size().getMaxTeams(); i++) {
            data.getPlayerSpawns().add(locations.get(String.valueOf(i)));
        }

        this.prepareWorld(world, locations.get("spectator"));
        this.rebuildTeams(map.size());

        World previous = this.selectedWorld;
        this.selectedMap = map;
        this.selectedWorld = world;
        if (previous != null && !previous.equals(world) && previous.getPlayers().isEmpty()) {
            Bukkit.unloadWorld(previous, false);
        }
        this.mlgWars.onMapLoaded(map);
        this.mlgWars.getLogger().info("Map " + map.name() + " (" + map.size().getName() + ") loaded");
        return true;
    }

    private void prepareWorld(World world, Location spectator) {
        world.setAutoSave(false);
        world.setSpawnLocation(spectator);
        world.setDifficulty(Difficulty.NORMAL);
        world.setGameRule(GameRules.MOB_DROPS, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setStorm(false);
        world.setThundering(false);
        world.setTime(1200);
        world.getEntities().stream().filter(entity -> !(entity instanceof Player)).forEach(org.bukkit.entity.Entity::remove);
    }

    private void rebuildTeams(Size size) {
        Data data = this.mlgWars.getData();

        // remember who was in which team before the teams are replaced
        List<GamePlayer> gamePlayers = new ArrayList<>(data.getGamePlayers().values());
        int[] previousTeams = gamePlayers.stream().mapToInt(GamePlayer::getPlayerMlgWarsTeamId).toArray();

        data.getGameTeams().clear();
        for (int i = 0; i < size.getMaxTeams(); i++) {
            float hue = (float) i / size.getMaxTeams();
            TextColor color = TextColor.color(java.awt.Color.HSBtoRGB(hue, 0.85f, 1f) & 0xFFFFFF);
            data.getGameTeams().put(i, new MlgWarsTeam(i, size.getTeamSize(), color));
        }

        for (int i = 0; i < gamePlayers.size(); i++) {
            GamePlayer gamePlayer = gamePlayers.get(i);
            gamePlayer.clearTeam();
            MlgWarsTeam team = data.getGameTeams().get(previousTeams[i]);
            if (team != null) {
                gamePlayer.setTeam(team);
            }
        }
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
