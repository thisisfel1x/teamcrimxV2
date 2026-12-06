package de.fel1x.teamcrimx.crimxutils.world;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.regex.Pattern;

/**
 * The worlds managed by the plugin, stored in {@code worlds.yml} with their generator, so a void
 * world is loaded as void world again. Worlds with autoload are loaded when the server starts.
 * Bukkit only creates and loads worlds on the main thread - so does this class.
 */
public final class WorldRegistry {

    /** new worlds get lower case names, their key is derived from the name */
    private static final Pattern NEW_NAME = Pattern.compile("[a-z0-9_\\-]{1,48}");
    /** existing folders may be named in any case */
    private static final Pattern FOLDER_NAME = Pattern.compile("[A-Za-z0-9_\\-]{1,48}");

    private final JavaPlugin plugin;
    private final File file;
    private final Map<String, WorldEntry> entries = new TreeMap<>();

    public WorldRegistry(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "worlds.yml");
        YamlConfiguration config = YamlConfiguration.loadConfiguration(this.file);
        ConfigurationSection worlds = config.getConfigurationSection("worlds");
        if (worlds == null) {
            return;
        }
        for (String name : worlds.getKeys(false)) {
            WorldPreset preset = WorldPreset.byId(worlds.getString(name + ".preset", "normal"));
            if (preset == null) {
                plugin.getLogger().warning("Unknown preset of world " + name + " - loaded as normal world");
                preset = WorldPreset.NORMAL;
            }
            this.entries.put(name, new WorldEntry(name, preset, worlds.getBoolean(name + ".autoload", true)));
        }
    }

    /** Loads every world with autoload (call once in onEnable) */
    public void loadAutoloaded() {
        for (WorldEntry entry : this.entries.values()) {
            if (entry.autoload() && Bukkit.getWorld(entry.name()) == null) {
                try {
                    this.load(entry);
                    this.plugin.getLogger().info("World " + entry.name() + " loaded");
                } catch (RuntimeException exception) {
                    this.plugin.getLogger().log(Level.SEVERE, "World " + entry.name() + " could not be loaded", exception);
                }
            }
        }
    }

    // ---------------------------------------------------------------- queries

    /** @return {@code true} if the name can be used for a new world */
    public static boolean isValidNewName(String name) {
        return NEW_NAME.matcher(name).matches();
    }

    /** @return {@code true} if the name can be the folder of an existing world (no paths) */
    public static boolean isValidFolderName(String name) {
        return FOLDER_NAME.matcher(name).matches();
    }

    public @Nullable WorldEntry get(String name) {
        WorldEntry entry = this.entries.get(name);
        if (entry != null) {
            return entry;
        }
        return this.entries.values().stream().filter(candidate -> candidate.name().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    public Collection<WorldEntry> getEntries() {
        return this.entries.values();
    }

    /** @return {@code true} if a world folder of that name exists in the world container */
    public boolean hasFolder(String name) {
        return new File(Bukkit.getWorldContainer(), name).isDirectory();
    }

    /** @return world folders (with a {@code level.dat}) that are neither loaded nor registered */
    public List<String> findUnregisteredFolders() {
        List<String> folders = new ArrayList<>();
        File[] files = Bukkit.getWorldContainer().listFiles(File::isDirectory);
        if (files == null) {
            return folders;
        }
        for (File folder : files) {
            String name = folder.getName();
            if (new File(folder, "level.dat").isFile() && Bukkit.getWorld(name) == null && !this.entries.containsKey(name)) {
                folders.add(name);
            }
        }
        folders.sort(String::compareTo);
        return folders;
    }

    public boolean isMainWorld(World world) {
        return world.equals(Bukkit.getWorlds().getFirst());
    }

    // ---------------------------------------------------------------- changes

    /**
     * Creates a new world and registers it with autoload.
     *
     * @param seed {@code null} for a random seed
     */
    public World create(String name, WorldPreset preset, @Nullable Long seed) {
        WorldCreator creator = preset.apply(new WorldCreator(name));
        if (seed != null) {
            creator.seed(seed);
        }
        World world = creator.createWorld();
        if (world == null) {
            throw new IllegalStateException("The world " + name + " could not be created");
        }
        if (preset.isVoid()) {
            this.buildVoidPlatform(world);
        }
        this.register(new WorldEntry(name, preset, true));
        return world;
    }

    /**
     * Loads a world folder; an unknown folder is registered with the given preset.
     */
    public World load(String name, WorldPreset preset) {
        WorldEntry entry = this.entries.get(name);
        if (entry == null) {
            entry = new WorldEntry(name, preset, true);
        }
        World world = this.load(entry);
        this.register(entry);
        return world;
    }

    private World load(WorldEntry entry) {
        World world = entry.preset().apply(new WorldCreator(entry.name())).createWorld();
        if (world == null) {
            throw new IllegalStateException("The world " + entry.name() + " could not be loaded");
        }
        return world;
    }

    /**
     * Unloads a world; players in it are sent to the spawn of the main world first.
     *
     * @return {@code false} if Bukkit refused (the main world can never be unloaded)
     */
    public boolean unload(World world, boolean save) {
        if (this.isMainWorld(world)) {
            return false;
        }
        Location fallback = Bukkit.getWorlds().getFirst().getSpawnLocation();
        for (Player player : List.copyOf(world.getPlayers())) {
            player.teleport(fallback);
        }
        return Bukkit.unloadWorld(world, save);
    }

    public void setAutoload(WorldEntry entry, boolean autoload) {
        this.register(entry.withAutoload(autoload));
    }

    /** Forgets a world; its folder stays untouched */
    public void remove(WorldEntry entry) {
        this.entries.remove(entry.name());
        this.save();
    }

    private void register(WorldEntry entry) {
        this.entries.put(entry.name(), entry);
        this.save();
    }

    private void buildVoidPlatform(World world) {
        int y = this.plugin.getConfig().getInt("void-spawn-y", 64);
        Material material = Material.matchMaterial(this.plugin.getConfig().getString("void-platform", "BEDROCK"));
        Block block = world.getBlockAt(0, y - 1, 0);
        block.setType(material != null && material.isBlock() ? material : Material.BEDROCK);
        world.setSpawnLocation(new Location(world, 0.5, y, 0.5));
    }

    private void save() {
        YamlConfiguration config = new YamlConfiguration();
        for (WorldEntry entry : this.entries.values()) {
            config.set("worlds." + entry.name() + ".preset", entry.preset().id());
            config.set("worlds." + entry.name() + ".autoload", entry.autoload());
        }
        try {
            config.save(this.file);
        } catch (IOException exception) {
            this.plugin.getLogger().log(Level.SEVERE, "Could not save worlds.yml", exception);
        }
    }
}
