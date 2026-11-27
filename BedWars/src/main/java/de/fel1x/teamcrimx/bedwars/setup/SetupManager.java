package de.fel1x.teamcrimx.bedwars.setup;

import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.arena.ArenaConfig;
import de.fel1x.teamcrimx.bedwars.arena.MapWorlds;
import de.fel1x.teamcrimx.bedwars.arena.Position;
import de.fel1x.teamcrimx.bedwars.game.GameMode;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Map setup on the setup server:
 * <ol>
 *     <li>{@code /bw setup import <ordner> <map>} converts a world folder of the server into a slime world in the database</li>
 *     <li>{@code /bw setup create <map> <modus>} creates the configuration and starts the setup</li>
 *     <li>Setup hotbar: bounds, then per team spawn, bed, shop and spawners; global spawners without team</li>
 *     <li>{@code /bw setup save} checks everything and saves map and configuration - complete maps are enabled</li>
 * </ol>
 */
public final class SetupManager {

    private static final Component PREFIX = Prefix.of("Setup", NamedTextColor.RED);

    private final BedWars bedWars;
    private final Map<UUID, SetupSession> sessions = new HashMap<>();

    public SetupManager(BedWars bedWars) {
        this.bedWars = bedWars;
        SetupTool.init(bedWars);
    }

    public static Component prefix() {
        return PREFIX;
    }

    public @Nullable SetupSession getSession(Player player) {
        return this.sessions.get(player.getUniqueId());
    }

    // ---------------------------------------------------------------- import

    public void importWorld(Player player, String folder, String mapName) {
        File worldFolder = new File(Bukkit.getWorldContainer(), folder);
        if (!worldFolder.isDirectory()) {
            player.sendMessage(Messages.error(PREFIX, "Der Ordner ", Messages.hl(folder), " existiert nicht im Server-Verzeichnis"));
            return;
        }
        if (Bukkit.getWorld(folder) != null) {
            player.sendMessage(Messages.error(PREFIX, "Die Welt ist geladen und kann nicht importiert werden"));
            return;
        }
        player.sendMessage(Messages.info(PREFIX, "Die Welt wird importiert"));
        MapWorlds worlds = this.bedWars.getMapWorlds();
        CrimxAPI.get().async(() -> {
            if (worlds.exists(mapName)) {
                return false;
            }
            worlds.importWorld(worldFolder, mapName);
            return true;
        }).whenComplete((imported, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                this.bedWars.getLogger().log(Level.SEVERE, "Import of " + folder + " failed", throwable);
                player.sendMessage(Messages.error(PREFIX, "Der Import ist fehlgeschlagen, siehe Konsole"));
            } else if (!imported) {
                player.sendMessage(Messages.error(PREFIX, "Eine Map mit diesem Namen existiert bereits"));
            } else {
                player.sendMessage(Messages.success(PREFIX, "Die Map ", Messages.hl(mapName), " wurde importiert, weiter mit /bw setup create"));
            }
        }));
    }

    // ---------------------------------------------------------------- create and edit

    public void create(Player player, String mapName, GameMode mode) {
        CrimxAPI.get().async(() -> {
            if (this.bedWars.getArenas().find(mapName) != null) {
                return "exists";
            }
            if (!this.bedWars.getMapWorlds().exists(mapName)) {
                return "missing";
            }
            this.bedWars.getArenas().save(new ArenaConfig(mapName, mode), false);
            return "ok";
        }).whenComplete((result, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                this.bedWars.getLogger().log(Level.SEVERE, "Map " + mapName + " could not be created", throwable);
                player.sendMessage(Messages.error(PREFIX, "Die Map konnte nicht angelegt werden, siehe Konsole"));
                return;
            }
            switch (result) {
                case "exists" -> player.sendMessage(Messages.error(PREFIX, "Die Map existiert bereits, nutze /bw setup edit"));
                case "missing" -> player.sendMessage(Messages.error(PREFIX, "Importiere die Welt zuerst mit /bw setup import"));
                default -> this.edit(player, mapName);
            }
        }));
    }

    public void edit(Player player, String mapName) {
        if (this.sessions.containsKey(player.getUniqueId())) {
            player.sendMessage(Messages.error(PREFIX, "Beende zuerst dein aktuelles Setup mit /bw setup leave"));
            return;
        }
        player.sendMessage(Messages.info(PREFIX, "Die Map wird geladen"));
        CrimxAPI.get().async(() -> {
            ArenaConfig arena = this.bedWars.getArenas().find(mapName);
            if (arena == null) {
                throw new IllegalArgumentException("unknown map");
            }
            World loaded = Bukkit.getWorld(arena.getWorldName());
            SlimeWorld world = loaded == null ? this.bedWars.getMapWorlds().read(arena.getName(), false) : null;
            return Map.entry(arena, java.util.Optional.ofNullable(world));
        }).whenComplete((result, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                player.sendMessage(Messages.error(PREFIX, "Die Map konnte nicht geladen werden ", Messages.hl("(" + rootMessage(throwable) + ")")));
                return;
            }
            ArenaConfig arena = result.getKey();
            World world = result.getValue().map(this.bedWars.getMapWorlds()::load).orElseGet(() -> Bukkit.getWorld(arena.getWorldName()));
            if (world == null || !player.isOnline()) {
                return;
            }
            world.setAutoSave(false);
            world.setGameRule(GameRules.ADVANCE_TIME, false);
            world.setGameRule(GameRules.ADVANCE_WEATHER, false);
            world.setGameRule(GameRules.SPAWN_MOBS, false);
            world.setTime(6000);

            SetupSession session = new SetupSession(arena, world);
            this.sessions.put(player.getUniqueId(), session);
            this.giveTools(player);
            player.setGameMode(org.bukkit.GameMode.CREATIVE);
            Position spectator = arena.getSpectator();
            player.teleportAsync(spectator != null ? spectator.toLocation(world) : world.getSpawnLocation());
            player.sendMessage(Messages.success(PREFIX, "Du richtest ", Messages.hl(arena.getName()), " (" + arena.getMode().getName() + ") ein"));
            this.sendTeam(player, session);
            this.sendMissing(player, arena);
        }));
    }

    private void giveTools(Player player) {
        player.getInventory().clear();
        for (SetupTool tool : SetupTool.values()) {
            player.getInventory().setItem(tool.getSlot(), tool.createItem());
        }
    }

    // ---------------------------------------------------------------- save and leave

    /**
     * Saves configuration and world. The map is enabled for game servers only if it is complete.
     */
    public void save(Player player) {
        SetupSession session = this.getSession(player);
        if (session == null) {
            player.sendMessage(Messages.error(PREFIX, "Du richtest gerade keine Map ein"));
            return;
        }
        ArenaConfig arena = session.getArena();
        List<String> missing = arena.validate();
        SlimeWorld snapshot = this.bedWars.getMapWorlds().snapshot(session.getWorld());

        CrimxAPI.get().async(() -> {
            this.bedWars.getMapWorlds().save(snapshot);
            this.bedWars.getArenas().save(arena, missing.isEmpty());
            return true;
        }).whenComplete((saved, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                this.bedWars.getLogger().log(Level.SEVERE, "Map " + arena.getName() + " could not be saved", throwable);
                player.sendMessage(Messages.error(PREFIX, "Die Map konnte nicht gespeichert werden, siehe Konsole"));
                return;
            }
            if (missing.isEmpty()) {
                player.sendMessage(Messages.success(PREFIX, "Die Map wurde gespeichert und ist nun spielbar"));
            } else {
                player.sendMessage(Messages.info(PREFIX, "Die Map wurde gespeichert, ist aber noch nicht spielbar"));
                this.sendMissing(player, arena);
            }
        }));
    }

    /**
     * Ends the setup without saving. The world stays loaded until nobody uses it.
     */
    public void leave(Player player) {
        SetupSession session = this.sessions.remove(player.getUniqueId());
        if (session == null) {
            player.sendMessage(Messages.error(PREFIX, "Du richtest gerade keine Map ein"));
            return;
        }
        player.getInventory().clear();
        player.teleportAsync(Bukkit.getWorlds().getFirst().getSpawnLocation()).thenRun(() -> Tasks.sync(() -> this.unloadIfUnused(session.getWorld())));
        player.sendMessage(Messages.info(PREFIX, "Du hast das Setup verlassen, nicht gespeicherte Änderungen sind verloren"));
    }

    public void handleQuit(Player player) {
        SetupSession session = this.sessions.remove(player.getUniqueId());
        if (session != null) {
            Bukkit.getScheduler().runTask(this.bedWars, () -> this.unloadIfUnused(session.getWorld()));
        }
    }

    private void unloadIfUnused(World world) {
        boolean used = this.sessions.values().stream().anyMatch(other -> other.getWorld().equals(world));
        if (!used && world.getPlayers().isEmpty()) {
            Bukkit.unloadWorld(world, false);
        }
    }

    public void closeAll() {
        this.sessions.clear();
    }

    // ---------------------------------------------------------------- info

    public void sendTeam(Player player, SetupSession session) {
        if (session.getTeam() == null) {
            player.sendMessage(Messages.info(PREFIX, "Spawner werden nun als ", Messages.hl("globale Spawner"), " (Mitte) gesetzt"));
        } else {
            player.sendMessage(Messages.info(PREFIX, "Du richtest nun ", Component.text("Team " + session.getTeam().getDisplayName(),
                    session.getTeam().getTextColor()), " ein"));
        }
    }

    public void sendMissing(Player player, ArenaConfig arena) {
        List<String> missing = arena.validate();
        if (missing.isEmpty()) {
            player.sendMessage(Messages.success(PREFIX, "Die Map ist vollständig, speichere sie mit /bw setup save"));
            return;
        }
        player.sendMessage(Messages.info(PREFIX, "Es fehlt noch:"));
        for (String entry : missing) {
            player.sendMessage(Component.text().append(Prefix.BULLET).append(Component.text(entry, NamedTextColor.GRAY)).build());
        }
    }

    public static String format(Location location) {
        return location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ();
    }

    private static String rootMessage(Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return root.getMessage() != null ? root.getMessage() : root.getClass().getSimpleName();
    }
}
