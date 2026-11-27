package de.fel1x.teamcrimx.mlgwars.commands;

import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.crimxpaper.world.SlimeMaps;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.enums.Size;
import de.fel1x.teamcrimx.mlgwars.maphandler.MapManager;
import de.fel1x.teamcrimx.mlgwars.objects.GameMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

/**
 * Setup of the waiting lobby and the maps. {@code /setup} toggles the setup mode, in which the
 * server is not joinable through quick join and nothing is protected.
 * <pre>
 * /setup setlobby | settop &lt;1-3&gt;
 * /setup import &lt;ordner&gt; &lt;map&gt; &lt;größe&gt;   world folder of the server -&gt; slime world + map
 * /setup migrate                           maps of the old version (plugins/MlgWars/maps/*.yml)
 * /setup list | info &lt;map&gt;
 * /setup edit &lt;map&gt;                        loads the map writable and teleports there
 * /setup saveworld &lt;map&gt;                   saves block changes of a writable map
 * /setup setspawn &lt;map&gt; &lt;nummer&gt; | setspectator &lt;map&gt;
 * /setup setloc &lt;map&gt; &lt;loc1|loc2&gt; | setmiddle &lt;map&gt; &lt;middle1|middle2&gt;
 * /setup builder &lt;map&gt; &lt;name&gt;
 * </pre>
 * Positions are set while standing in the world of the map. Changes take effect after a restart.
 */
public class SetupCommand implements TabExecutor {

    private static final List<String> SUB_COMMANDS = List.of("setlobby", "settop", "import", "migrate", "list", "info", "edit",
            "saveworld", "setspawn", "setspectator", "setloc", "setmiddle", "builder");
    private static final List<String> MAP_COMMANDS = List.of("info", "edit", "saveworld", "setspawn", "setspectator", "setloc",
            "setmiddle", "builder");

    private final MlgWars mlgWars;

    public SetupCommand(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (args.length == 0) {
            this.mlgWars.setInSetup(!this.mlgWars.isInSetup());
            player.sendMessage(Messages.info(Prefix.MLGWARS, "Der Setup-Modus ist nun ",
                    Messages.hl(this.mlgWars.isInSetup() ? "aktiviert" : "deaktiviert")));
            return true;
        }
        if (!this.mlgWars.isInSetup()) {
            player.sendMessage(Messages.error(Prefix.MLGWARS, "Aktiviere zuerst den Setup-Modus mit /setup"));
            return true;
        }

        String subCommand = args[0].toLowerCase(Locale.ROOT);
        MapManager maps = this.mlgWars.getMapManager();
        switch (subCommand) {
            case "setlobby" -> player.sendMessage(this.saved("lobby", this.mlgWars.getLobbyWorld().saveLocation("lobby", player.getLocation())));
            case "settop" -> {
                int place = args.length == 2 ? parse(args[1]) : -1;
                player.sendMessage(place < 1 || place > 3 ? usage("settop <1-3>")
                        : this.saved("TOP" + place, this.mlgWars.getLobbyWorld().saveLocation("TOP" + place, player.getLocation())));
            }
            case "import" -> this.importMap(player, args);
            case "migrate" -> {
                player.sendMessage(Messages.info(Prefix.MLGWARS, "Die alten Maps werden importiert"));
                CrimxAPI.get().async(maps::migrateLegacyMaps).whenComplete((results, throwable) -> Tasks.sync(() -> {
                    if (throwable != null) {
                        this.mlgWars.getLogger().log(Level.SEVERE, "Migration failed", throwable);
                        player.sendMessage(Messages.error(Prefix.MLGWARS, "Die Migration ist fehlgeschlagen, siehe Konsole"));
                        return;
                    }
                    results.forEach(line -> player.sendMessage(Component.text().append(Prefix.BULLET)
                            .append(Component.text(line, NamedTextColor.GRAY)).build()));
                }));
            }
            case "list" -> player.sendMessage(Messages.info(Prefix.MLGWARS, "Maps: ", Messages.hl(maps.getMaps().isEmpty() ? "keine"
                    : String.join(", ", maps.getMaps().stream().map(map -> map.name() + " (" + map.size().getName() + ")").toList()))));
            default -> {
                if (!MAP_COMMANDS.contains(subCommand)) {
                    player.sendMessage(usage("<" + String.join("|", SUB_COMMANDS) + ">"));
                    return true;
                }
                GameMap map = args.length >= 2 ? maps.getMap(args[1]) : null;
                if (map == null) {
                    player.sendMessage(Messages.error(Prefix.MLGWARS, "Diese Map existiert nicht"));
                    return true;
                }
                this.mapCommand(player, maps, map, subCommand, args);
            }
        }
        return true;
    }

    private void importMap(Player player, String[] args) {
        Size size = args.length == 4 ? Size.byName(args[3]) : null;
        if (size == null) {
            player.sendMessage(usage("import <Ordner> <Map> <" + String.join("|", Arrays.stream(Size.values()).map(Size::getName).toList()) + ">"));
            return;
        }
        File folder = new File(Bukkit.getWorldContainer(), args[1]);
        if (!folder.isDirectory() || Bukkit.getWorld(args[1]) != null) {
            player.sendMessage(Messages.error(Prefix.MLGWARS, "Der Ordner existiert nicht im Server-Verzeichnis oder die Welt ist geladen"));
            return;
        }
        String name = args[2];
        player.sendMessage(Messages.info(Prefix.MLGWARS, "Die Welt wird importiert"));
        CrimxAPI.get().async(() -> this.mlgWars.getMapManager().importMap(folder, name, size)).whenComplete((imported, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                this.mlgWars.getLogger().log(Level.SEVERE, "Import of " + folder + " failed", throwable);
                player.sendMessage(Messages.error(Prefix.MLGWARS, "Der Import ist fehlgeschlagen, siehe Konsole"));
            } else if (!imported) {
                player.sendMessage(Messages.error(Prefix.MLGWARS, "Eine Map mit diesem Namen existiert bereits"));
            } else {
                player.sendMessage(Messages.success(Prefix.MLGWARS, "Die Map ", Messages.hl(name + " (" + size.getName() + ")"),
                        " wurde importiert, weiter mit /setup edit ", name));
            }
        }));
    }

    private void mapCommand(Player player, MapManager maps, GameMap map, String subCommand, String[] args) {
        switch (subCommand) {
            case "info" -> {
                List<String> missing = map.missing();
                player.sendMessage(missing.isEmpty()
                        ? Messages.success(Prefix.MLGWARS, map.name(), " ist vollständig")
                        : Messages.info(Prefix.MLGWARS, "Es fehlt noch ", Messages.hl(String.join(", ", missing))));
            }
            case "edit" -> this.edit(player, maps, map);
            case "saveworld" -> {
                World world = maps.getWorlds().getLoaded(map.name());
                if (world == null || !maps.getWorlds().isWritable(world)) {
                    player.sendMessage(Messages.error(Prefix.MLGWARS, "Die Map ist nicht beschreibbar geladen, nutze zuerst /setup edit"));
                    return;
                }
                SlimeWorld snapshot = maps.getWorlds().snapshot(world);
                CrimxAPI.get().async(() -> maps.getWorlds().save(snapshot)).whenComplete((ignored, throwable) -> Tasks.sync(() ->
                        player.sendMessage(throwable == null ? Messages.success(Prefix.MLGWARS, "Die Welt wurde gespeichert")
                                : Messages.error(Prefix.MLGWARS, "Die Welt konnte nicht gespeichert werden"))));
            }
            case "builder" -> {
                if (args.length < 3) {
                    player.sendMessage(usage("builder <Map> <Name>"));
                    return;
                }
                maps.setBuilder(map, String.join(" ", Arrays.copyOfRange(args, 2, args.length)));
                player.sendMessage(Messages.success(Prefix.MLGWARS, "Der Erbauer wurde gesetzt"));
            }
            default -> {
                String key = this.positionKey(player, map, subCommand, args);
                if (key == null) {
                    return;
                }
                if (maps.setPosition(map, key, player.getLocation())) {
                    player.sendMessage(Messages.info(Prefix.MLGWARS, Messages.hl(map.name() + " » " + key), " wurde gesetzt"));
                } else {
                    player.sendMessage(Messages.error(Prefix.MLGWARS, "Du musst in der Welt der Map stehen (/setup edit ", map.name(), ")"));
                }
            }
        }
    }

    private void edit(Player player, MapManager maps, GameMap map) {
        SlimeMaps worlds = maps.getWorlds();
        World loaded = worlds.getLoaded(map.name());
        if (loaded != null) {
            this.teleport(player, map, loaded);
            return;
        }
        player.sendMessage(Messages.info(Prefix.MLGWARS, "Die Map wird geladen"));
        CrimxAPI.get().async(() -> worlds.read(map.name(), false)).whenComplete((slimeWorld, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                this.mlgWars.getLogger().log(Level.WARNING, "Map " + map.name() + " could not be loaded", throwable);
                player.sendMessage(Messages.error(Prefix.MLGWARS, "Die Map konnte nicht geladen werden"));
                return;
            }
            World world = worlds.load(slimeWorld);
            world.setAutoSave(false);
            this.teleport(player, map, world);
        }));
    }

    private void teleport(Player player, GameMap map, World world) {
        Position spectator = map.position("spectator");
        player.setGameMode(GameMode.CREATIVE);
        player.teleportAsync(spectator != null ? spectator.toLocation(world) : world.getSpawnLocation());
        player.sendMessage(Messages.info(Prefix.MLGWARS, "Du bist in ", Messages.hl(map.name()),
                ", Blockänderungen speicherst du mit /setup saveworld ", map.name()));
    }

    private String positionKey(Player player, GameMap map, String subCommand, String[] args) {
        switch (subCommand) {
            case "setspectator" -> {
                return "spectator";
            }
            case "setspawn" -> {
                int number = args.length == 3 ? parse(args[2]) : -1;
                if (number < 1 || number > map.size().getMaxTeams()) {
                    player.sendMessage(usage("setspawn <Map> <1-" + map.size().getMaxTeams() + ">"));
                    return null;
                }
                return String.valueOf(number);
            }
            case "setloc", "setmiddle" -> {
                List<String> keys = subCommand.equals("setloc") ? List.of("loc1", "loc2") : List.of("middle1", "middle2");
                if (args.length != 3 || !keys.contains(args[2].toLowerCase(Locale.ROOT))) {
                    player.sendMessage(usage(subCommand + " <Map> <" + String.join("|", keys) + ">"));
                    return null;
                }
                return args[2].toLowerCase(Locale.ROOT);
            }
            default -> {
                return null;
            }
        }
    }

    private Component saved(String what, boolean success) {
        return success ? Messages.info(Prefix.MLGWARS, Messages.hl(what), " wurde gesetzt")
                : Messages.error(Prefix.MLGWARS, "Die Position konnte nicht gespeichert werden");
    }

    private static Component usage(String usage) {
        return Messages.error(Prefix.MLGWARS, "Nutzung: /setup " + usage);
    }

    private static int parse(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return SUB_COMMANDS.stream().filter(sub -> sub.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        String subCommand = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2 && MAP_COMMANDS.contains(subCommand)) {
            return this.mlgWars.getMapManager().getMaps().stream().map(GameMap::name)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 3) {
            return switch (subCommand) {
                case "setloc" -> List.of("loc1", "loc2");
                case "setmiddle" -> List.of("middle1", "middle2");
                case "settop" -> List.of("1", "2", "3");
                default -> List.of();
            };
        }
        if (args.length == 4 && subCommand.equals("import")) {
            return Arrays.stream(Size.values()).map(Size::getName).toList();
        }
        return List.of();
    }
}
