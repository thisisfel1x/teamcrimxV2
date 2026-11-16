package de.fel1x.teamcrimx.mlgwars.maphandler;

import de.dytanic.cloudnet.common.document.gson.JsonDocument;
import de.dytanic.cloudnet.wrapper.Wrapper;
import de.fel1x.teamcrimx.crimxpaper.utils.Cuboid;
import de.fel1x.teamcrimx.mlgwars.Data;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.enums.Size;
import de.fel1x.teamcrimx.mlgwars.enums.Spawns;
import de.fel1x.teamcrimx.mlgwars.objects.GameMap;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.objects.MlgWarsTeam;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * Knows all maps ({@code plugins/MlgWars/maps/*.yml}, read once on startup) and loads the
 * selected one: world, spawns, regions and the teams of the round.
 */
public final class MapManager {

    /** Why a map cannot be forced */
    public enum ForceResult {
        SUCCESS,
        ALREADY_SELECTED,
        /** The map is for another team size than the server was started with */
        WRONG_TEAM_SIZE,
        /** The map has fewer slots than the current one (or than players online) */
        TOO_SMALL,
        /** The round is about to start or already running */
        TOO_LATE,
        /** The map is not set up completely */
        BROKEN
    }

    private final MlgWars mlgWars;
    private final File mapFolder;
    private final List<GameMap> maps = new ArrayList<>();
    private @Nullable GameMap selectedMap;

    public MapManager(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
        this.mapFolder = new File(mlgWars.getDataFolder(), "maps");
        this.readMaps();
    }

    private void readMaps() {
        File[] files = this.mapFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            FileConfiguration config = YamlConfiguration.loadConfiguration(file);
            String name = config.getString("name", file.getName().replace(".yml", ""));
            Size size = Size.byName(config.getString("size"));
            if (size == null) {
                this.mlgWars.getLogger().warning("Map " + name + " has no valid size and is ignored");
                continue;
            }
            this.maps.add(new GameMap(name, config.getString("builder", "Unbekannt"), size, config));
        }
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

    // ---------------------------------------------------------------- selection

    /**
     * Picks and loads a random map. If the lobby requested a mode for this service
     * (service property {@code team}), only maps of that mode are considered.
     *
     * @return {@code false} if no map could be loaded
     */
    public boolean selectInitialMap() {
        List<GameMap> candidates = new ArrayList<>(this.maps);

        JsonDocument properties = Wrapper.getInstance().getServiceConfiguration().getProperties();
        if (properties != null && properties.contains("team")) {
            boolean team = properties.getBoolean("team");
            candidates.removeIf(map -> (map.size().getTeamSize() > 1) != team);
        }

        // a broken map must not take the whole server down - try the next one
        while (!candidates.isEmpty()) {
            GameMap map = candidates.remove(ThreadLocalRandom.current().nextInt(candidates.size()));
            if (this.load(map)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether a map may replace the current one. Nobody is ever kicked for a map change:
     * a map with fewer slots is refused unless {@code forcemap.allow-smaller-maps} is enabled
     * and everybody who is online still fits.
     */
    public ForceResult canForce(GameMap map) {
        if (!this.mlgWars.getGamestateHandler().isLobbyPhase() || this.mlgWars.getLobbyCountdown() <= 10) {
            return ForceResult.TOO_LATE;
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
     * Replaces the current map. Players keep their team if it still exists on the new map.
     */
    public ForceResult force(GameMap map) {
        ForceResult result = this.canForce(map);
        if (result != ForceResult.SUCCESS) {
            return result;
        }

        GameMap previous = this.selectedMap;
        if (!this.load(map)) {
            // restore the old map so the server stays playable
            if (previous != null) {
                this.load(previous);
            }
            return ForceResult.BROKEN;
        }
        return ForceResult.SUCCESS;
    }

    // ---------------------------------------------------------------- loading

    /**
     * Loads a map and rebuilds the teams.
     *
     * @return {@code false} if a position of the map is missing - the current state is untouched then
     */
    public boolean load(GameMap map) {
        Size size = map.size();
        FileConfiguration config = map.config();

        String worldName = config.getString("spectator.World");
        if (worldName == null) {
            return this.fail(map, "spectator");
        }
        if (Bukkit.getWorld(worldName) == null && Bukkit.createWorld(new WorldCreator(worldName)) == null) {
            return this.fail(map, "world " + worldName);
        }

        // read everything first, apply afterwards - a broken map never leaves a half loaded state
        Location spectator = this.readLocation(config, "spectator");
        Location loc1 = this.readLocation(config, "loc1");
        Location loc2 = this.readLocation(config, "loc2");
        Location middle1 = this.readLocation(config, "middle1");
        Location middle2 = this.readLocation(config, "middle2");
        if (spectator == null || loc1 == null || loc2 == null || middle1 == null || middle2 == null) {
            return this.fail(map, "spectator / loc1 / loc2 / middle1 / middle2");
        }

        List<Location> spawns = new ArrayList<>();
        for (int i = 1; i <= size.getMaxTeams(); i++) {
            Location spawn = this.readLocation(config, String.valueOf(i));
            if (spawn == null) {
                return this.fail(map, "spawn " + i);
            }
            spawns.add(spawn);
        }

        Data data = this.mlgWars.getData();
        Spawns.SPECTATOR.setLocation(spectator);
        Spawns.LOC_1.setLocation(loc1);
        Spawns.LOC_2.setLocation(loc2);
        Spawns.MIDDLE_1.setLocation(middle1);
        Spawns.MIDDLE_2.setLocation(middle2);
        data.setMapRegion(new Cuboid(loc1, loc2));
        data.setMiddleRegion(new Cuboid(middle1, middle2));
        data.getPlayerSpawns().clear();
        data.getPlayerSpawns().addAll(spawns);

        this.prepareWorld(spectator);
        this.rebuildTeams(size);

        this.selectedMap = map;
        this.mlgWars.onMapLoaded(map);
        this.mlgWars.getLogger().info("Map " + map.name() + " (" + size.getName() + ") loaded");
        return true;
    }

    private void prepareWorld(Location spectator) {
        World world = spectator.getWorld();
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

    private boolean fail(GameMap map, String missing) {
        this.mlgWars.getLogger().warning("Map " + map.name() + " cannot be loaded, missing: " + missing);
        return false;
    }

    private @Nullable Location readLocation(FileConfiguration config, String key) {
        String worldName = config.getString(key + ".World");
        World world = worldName != null ? Bukkit.getWorld(worldName) : null;
        if (world == null) {
            return null;
        }
        return new Location(world, config.getDouble(key + ".X"), config.getDouble(key + ".Y"), config.getDouble(key + ".Z"),
                (float) config.getDouble(key + ".Yaw"), (float) config.getDouble(key + ".Pitch"));
    }

    // ---------------------------------------------------------------- setup

    public boolean createMap(String name, Size size) {
        if (this.getMap(name) != null) {
            return false;
        }
        FileConfiguration config = new YamlConfiguration();
        config.set("name", name);
        config.set("size", size.getName());
        GameMap map = new GameMap(name, "Unbekannt", size, config);
        this.maps.add(map);
        return this.save(map);
    }

    public boolean saveLocation(GameMap map, String key, Location location) {
        FileConfiguration config = map.config();
        config.set(key + ".World", location.getWorld().getName());
        config.set(key + ".X", location.getX());
        config.set(key + ".Y", location.getY());
        config.set(key + ".Z", location.getZ());
        config.set(key + ".Yaw", location.getYaw());
        config.set(key + ".Pitch", location.getPitch());
        return this.save(map);
    }

    private boolean save(GameMap map) {
        try {
            map.config().save(new File(this.mapFolder, map.name() + ".yml"));
            return true;
        } catch (IOException exception) {
            this.mlgWars.getLogger().log(Level.SEVERE, "Could not save map " + map.name(), exception);
            return false;
        }
    }
}
