package de.fel1x.teamcrimx.crimxlobby.spawn;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.logging.Level;

/**
 * Loads the lobby positions once from {@code spawns.yml} and keeps them in memory.
 */
public final class SpawnManager {

    private final Plugin plugin;
    private final File file;
    private final FileConfiguration config;
    private final Map<Spawn, Location> locations = new EnumMap<>(Spawn.class);

    public SpawnManager(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "spawns.yml");
        this.config = YamlConfiguration.loadConfiguration(this.file);
    }

    public void load() {
        for (Spawn spawn : Spawn.values()) {
            String worldName = this.config.getString(spawn.name() + ".World");
            if (worldName == null) {
                if (!spawn.isOptional()) {
                    this.plugin.getLogger().warning("Position " + spawn.name() + " is not set (/setup)");
                }
                continue;
            }

            World world = Bukkit.getWorld(worldName);
            if (world == null) {
                world = Bukkit.createWorld(new WorldCreator(worldName));
            }
            this.locations.put(spawn, new Location(world,
                    this.config.getDouble(spawn.name() + ".X"),
                    this.config.getDouble(spawn.name() + ".Y"),
                    this.config.getDouble(spawn.name() + ".Z"),
                    (float) this.config.getDouble(spawn.name() + ".Yaw"),
                    (float) this.config.getDouble(spawn.name() + ".Pitch")));
        }
    }

    /**
     * @return a copy of the position or {@code null} if it has not been set up yet
     */
    public @Nullable Location get(Spawn spawn) {
        Location location = this.locations.get(spawn);
        return location != null ? location.clone() : null;
    }

    /** @return {@code false} if the file could not be written */
    public boolean remove(Spawn spawn) {
        this.config.set(spawn.name(), null);
        try {
            this.config.save(this.file);
        } catch (IOException exception) {
            this.plugin.getLogger().log(Level.SEVERE, "Could not save spawns.yml", exception);
            return false;
        }
        this.locations.remove(spawn);
        return true;
    }

    public boolean save(Spawn spawn, Location location) {
        Location centered = location.toCenterLocation();
        centered.setYaw(location.getYaw());
        centered.setPitch(location.getPitch());

        this.config.set(spawn.name() + ".World", centered.getWorld().getName());
        this.config.set(spawn.name() + ".X", centered.getX());
        this.config.set(spawn.name() + ".Y", centered.getY());
        this.config.set(spawn.name() + ".Z", centered.getZ());
        this.config.set(spawn.name() + ".Yaw", centered.getYaw());
        this.config.set(spawn.name() + ".Pitch", centered.getPitch());

        try {
            this.config.save(this.file);
        } catch (IOException exception) {
            this.plugin.getLogger().log(Level.SEVERE, "Could not save spawns.yml", exception);
            return false;
        }
        this.locations.put(spawn, centered);
        return true;
    }
}
