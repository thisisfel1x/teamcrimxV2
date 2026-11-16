package de.fel1x.teamcrimx.mlgwars.maphandler;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxapi.user.NetworkUser;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.npc.NpcFactory;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.enums.Spawns;
import de.fel1x.teamcrimx.mlgwars.utils.MlgTextures;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bson.Document;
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
import java.util.UUID;
import java.util.logging.Level;

/**
 * The waiting lobby: its spawn and the NPCs of the three best players
 * ({@code plugins/MlgWars/spawns.yml}, keys {@code lobby}, {@code TOP1} - {@code TOP3}).
 */
public final class LobbyWorld {

    private final MlgWars mlgWars;
    private final File file;
    private final FileConfiguration config;

    public LobbyWorld(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
        this.file = new File(mlgWars.getDataFolder(), "spawns.yml");
        this.config = YamlConfiguration.loadConfiguration(this.file);
    }

    /**
     * @return {@code false} if the lobby spawn has not been set up
     */
    public boolean load() {
        String worldName = this.config.getString("lobby.World");
        if (worldName == null) {
            this.mlgWars.getLogger().warning("Der Lobby-Spawn wurde nicht gesetzt (/setup setlobby)");
            return false;
        }
        if (Bukkit.getWorld(worldName) == null) {
            Bukkit.createWorld(new WorldCreator(worldName));
        }

        Location lobby = this.readLocation("lobby");
        if (lobby == null) {
            return false;
        }
        Spawns.LOBBY.setLocation(lobby);

        World world = lobby.getWorld();
        world.setSpawnLocation(lobby);
        world.setDifficulty(Difficulty.NORMAL);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.MOB_DROPS, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setStorm(false);
        world.setThundering(false);
        world.setTime(1200);
        world.getEntities().stream().filter(entity -> !(entity instanceof Player)).forEach(org.bukkit.entity.Entity::remove);

        this.spawnTopPlayers();
        return true;
    }

    // ranking and skins come from the database - loaded off the main thread, spawned on it
    private void spawnTopPlayers() {
        Tasks.async(() -> {
            List<TopPlayer> top = new ArrayList<>();
            for (Document document : this.mlgWars.getStatsService().getTop(3)) {
                UUID uniqueId = UUID.fromString(document.getString("_id"));
                NetworkUser user = CrimxAPI.get().users().find(uniqueId);
                top.add(new TopPlayer(CrimxAPI.get().network().getDisplayName(uniqueId),
                        user != null && !user.skinTexture().isEmpty() ? user.skinTexture() : MlgTextures.EMPTY_TOP_TEXTURE,
                        user != null && !user.skinSignature().isEmpty() ? user.skinSignature() : MlgTextures.EMPTY_TOP_SIGNATURE));
            }
            return top;
        }, top -> {
            NpcFactory factory = CrimxPaper.getInstance().getNpcFactory();
            for (int i = 0; i < 3; i++) {
                Location location = this.readLocation("TOP" + (i + 1));
                if (location == null) {
                    continue;
                }
                TopPlayer player = i < top.size() ? top.get(i) : new TopPlayer(
                        Component.text("Nicht besetzt", NamedTextColor.RED),
                        MlgTextures.EMPTY_TOP_TEXTURE, MlgTextures.EMPTY_TOP_SIGNATURE);

                factory.spawn(location, player.texture(), player.signature(), true);
                factory.spawnHeader(location, Component.text().append(Component.text("#" + (i + 1), NamedTextColor.GRAY))
                        .append(Prefix.SEPARATOR).append(player.name()).build());
            }
        });
    }

    public boolean saveLocation(String key, Location location) {
        this.config.set(key + ".World", location.getWorld().getName());
        this.config.set(key + ".X", location.getX());
        this.config.set(key + ".Y", location.getY());
        this.config.set(key + ".Z", location.getZ());
        this.config.set(key + ".Yaw", location.getYaw());
        this.config.set(key + ".Pitch", location.getPitch());
        try {
            this.config.save(this.file);
            return true;
        } catch (IOException exception) {
            this.mlgWars.getLogger().log(Level.SEVERE, "Could not save spawns.yml", exception);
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

    private record TopPlayer(Component name, String texture, String signature) {
    }
}
