package de.fel1x.teamcrimx.crimxpaper.game;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxapi.user.NetworkUser;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.npc.Npc;
import de.fel1x.teamcrimx.crimxpaper.npc.NpcManager;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.Heads;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;

/**
 * The waiting lobby of a game server: its spawn and the NPCs of the three best players
 * ({@code plugins/<Game>/spawns.yml}, keys {@code lobby}, {@code TOP1} - {@code TOP3}).
 */
public class WaitingLobby {

    private final Plugin plugin;
    private final File file;
    private final FileConfiguration config;
    private final Supplier<List<UUID>> topPlayers;
    private @Nullable Location spawn;

    /**
     * @param topPlayers the best players, best first. Called off the main thread and may block
     */
    public WaitingLobby(Plugin plugin, Supplier<List<UUID>> topPlayers) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "spawns.yml");
        this.config = YamlConfiguration.loadConfiguration(this.file);
        this.topPlayers = topPlayers;
    }

    /**
     * @return the spawn of the waiting lobby or {@code null} if it has not been set up
     */
    public @Nullable Location getSpawn() {
        return this.spawn != null ? this.spawn.clone() : null;
    }

    /**
     * @return {@code false} if the lobby spawn has not been set up
     */
    public boolean load() {
        String worldName = this.config.getString("lobby.World");
        if (worldName == null) {
            this.plugin.getLogger().warning("Der Lobby-Spawn wurde nicht gesetzt (/setup setlobby)");
            return false;
        }
        if (Bukkit.getWorld(worldName) == null) {
            Bukkit.createWorld(new WorldCreator(worldName));
        }

        Location lobby = this.readLocation("lobby");
        if (lobby == null) {
            return false;
        }
        this.spawn = lobby;

        World world = lobby.getWorld();
        prepareWorld(world, lobby);
        world.getEntities().stream().filter(entity -> !(entity instanceof Player)).forEach(org.bukkit.entity.Entity::remove);

        this.spawnTopPlayers();
        return true;
    }

    /** Game rules of a waiting lobby world */
    public static void prepareWorld(World world, Location spawn) {
        world.setSpawnLocation(spawn);
        world.setDifficulty(Difficulty.NORMAL);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.MOB_DROPS, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setStorm(false);
        world.setThundering(false);
        world.setTime(1200);
    }

    /** @return name of the world folder the lobby spawn was set in, {@code null} if not set up */
    public @Nullable String getWorldName() {
        return this.config.getString("lobby.World");
    }

    /**
     * @param key   {@code lobby} or {@code TOP1} - {@code TOP3}
     * @param world the world the position is used in (e.g. a copy of the lobby world)
     * @return the saved position in that world, {@code null} if not set
     */
    public @Nullable Location getPosition(String key, World world) {
        if (!this.config.contains(key + ".X")) {
            return null;
        }
        return new Location(world, this.config.getDouble(key + ".X"), this.config.getDouble(key + ".Y"),
                this.config.getDouble(key + ".Z"), (float) this.config.getDouble(key + ".Yaw"),
                (float) this.config.getDouble(key + ".Pitch"));
    }

    /** @return the best players with name and skin; blocks */
    public List<TopPlayer> loadTopPlayers() {
        List<TopPlayer> top = new ArrayList<>();
        for (UUID uniqueId : this.topPlayers.get()) {
            NetworkUser user = CrimxAPI.get().users().find(uniqueId);
            top.add(new TopPlayer(CrimxAPI.get().network().getDisplayName(uniqueId),
                    user != null && !user.skinTexture().isEmpty() ? user.skinTexture() : Heads.EMPTY_NPC_TEXTURE,
                    user != null && !user.skinSignature().isEmpty() ? user.skinSignature() : Heads.EMPTY_NPC_SIGNATURE));
        }
        return top;
    }

    /**
     * Spawns the NPCs of the best players into a world (main thread).
     *
     * @return the NPCs (with their headers), to be removed when the world goes away
     */
    public List<Npc> spawnTopPlayers(List<TopPlayer> top, World world) {
        NpcManager npcs = CrimxPaper.getInstance().getNpcManager();
        List<Npc> spawned = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Location location = this.getPosition("TOP" + (i + 1), world);
            if (location == null) {
                continue;
            }
            TopPlayer player = i < top.size() ? top.get(i) : new TopPlayer(
                    Component.text("Nicht besetzt", NamedTextColor.RED),
                    Heads.EMPTY_NPC_TEXTURE, Heads.EMPTY_NPC_SIGNATURE);
            spawned.add(npcs.builder(location)
                    .skin(player.texture(), player.signature())
                    .header(Component.text().append(Component.text("#" + (i + 1), NamedTextColor.GRAY))
                            .append(Prefix.SEPARATOR).append(player.name()).build())
                    .spawn());
        }
        return spawned;
    }

    // ranking and skins come from the database - loaded off the main thread, spawned on it
    private void spawnTopPlayers() {
        Tasks.async(this::loadTopPlayers, top -> {
            if (this.spawn != null) {
                this.spawnTopPlayers(top, this.spawn.getWorld());
            }
        });
    }

    public boolean saveLocation(String key, Location location) {
        return this.saveLocation(key, location, location.getWorld().getName());
    }

    /**
     * Saves a position with another world name: on a match server players stand in a copy of the
     * lobby world, the position belongs to the original folder.
     */
    public boolean saveLocation(String key, Location location, String worldName) {
        this.config.set(key + ".World", worldName);
        this.config.set(key + ".X", location.getX());
        this.config.set(key + ".Y", location.getY());
        this.config.set(key + ".Z", location.getZ());
        this.config.set(key + ".Yaw", location.getYaw());
        this.config.set(key + ".Pitch", location.getPitch());
        try {
            this.config.save(this.file);
            return true;
        } catch (IOException exception) {
            this.plugin.getLogger().log(Level.SEVERE, "Could not save spawns.yml", exception);
            return false;
        }
    }

    private @Nullable Location readLocation(String key) {
        String worldName = this.config.getString(key + ".World");
        World world = worldName != null ? Bukkit.getWorld(worldName) : null;
        if (world == null) {
            return null;
        }
        return new Location(world, this.config.getDouble(key + ".X"), this.config.getDouble(key + ".Y"),
                this.config.getDouble(key + ".Z"), (float) this.config.getDouble(key + ".Yaw"),
                (float) this.config.getDouble(key + ".Pitch"));
    }

    /** A player of the ranking as NPC */
    public record TopPlayer(Component name, String texture, String signature) {
    }
}
