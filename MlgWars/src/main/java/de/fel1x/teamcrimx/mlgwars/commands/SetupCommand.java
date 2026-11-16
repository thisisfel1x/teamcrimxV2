package de.fel1x.teamcrimx.mlgwars.commands;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.enums.Size;
import de.fel1x.teamcrimx.mlgwars.objects.GameMap;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Setup of the waiting lobby and the maps. {@code /setup} toggles the setup mode, in which the
 * server is not joinable through quick join and nothing is protected.
 * <pre>
 * /setup setlobby
 * /setup settop &lt;1-3&gt;
 * /setup create &lt;map&gt; &lt;size&gt;
 * /setup setspawn &lt;map&gt; &lt;number&gt;
 * /setup setspectator &lt;map&gt;
 * /setup setloc &lt;map&gt; &lt;loc1|loc2&gt;
 * /setup setmiddle &lt;map&gt; &lt;middle1|middle2&gt;
 * </pre>
 * Changes take effect after a restart.
 */
public class SetupCommand implements TabExecutor {

    private static final List<String> SUB_COMMANDS = List.of("setlobby", "settop", "create", "setspawn",
            "setspectator", "setloc", "setmiddle");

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
        Component result = switch (subCommand) {
            case "setlobby" -> this.saved("lobby", this.mlgWars.getLobbyWorld().saveLocation("lobby", player.getLocation()));
            case "settop" -> {
                int place = args.length == 2 ? parse(args[1]) : -1;
                yield place < 1 || place > 3 ? usage("settop <1-3>")
                        : this.saved("TOP" + place, this.mlgWars.getLobbyWorld().saveLocation("TOP" + place, player.getLocation()));
            }
            case "create" -> {
                Size size = args.length == 3 ? Size.byName(args[2]) : null;
                if (size == null) {
                    yield usage("create <Map> <" + String.join("|", Arrays.stream(Size.values()).map(Size::getName).toList()) + ">");
                }
                yield this.mlgWars.getMapManager().createMap(args[1], size)
                        ? Messages.info(Prefix.MLGWARS, "Die Map ", Messages.hl(args[1] + " (" + size.getName() + ")"), " wurde erstellt")
                        : Messages.error(Prefix.MLGWARS, "Die Map existiert bereits oder konnte nicht gespeichert werden");
            }
            case "setspawn", "setspectator", "setloc", "setmiddle" -> this.setMapLocation(player, subCommand, args);
            default -> usage("<" + String.join("|", SUB_COMMANDS) + ">");
        };
        player.sendMessage(result);
        return true;
    }

    private Component setMapLocation(Player player, String subCommand, String[] args) {
        GameMap map = args.length >= 2 ? this.mlgWars.getMapManager().getMap(args[1]) : null;
        if (map == null) {
            return Messages.error(Prefix.MLGWARS, "Diese Map existiert nicht");
        }

        String key;
        switch (subCommand) {
            case "setspectator" -> key = "spectator";
            case "setspawn" -> {
                int number = args.length == 3 ? parse(args[2]) : -1;
                if (number < 1 || number > map.size().getMaxTeams()) {
                    return usage("setspawn <Map> <1-" + map.size().getMaxTeams() + ">");
                }
                key = String.valueOf(number);
            }
            case "setloc" -> {
                if (args.length != 3 || !List.of("loc1", "loc2").contains(args[2].toLowerCase(Locale.ROOT))) {
                    return usage("setloc <Map> <loc1|loc2>");
                }
                key = args[2].toLowerCase(Locale.ROOT);
            }
            default -> {
                if (args.length != 3 || !List.of("middle1", "middle2").contains(args[2].toLowerCase(Locale.ROOT))) {
                    return usage("setmiddle <Map> <middle1|middle2>");
                }
                key = args[2].toLowerCase(Locale.ROOT);
            }
        }
        return this.saved(map.name() + " » " + key, this.mlgWars.getMapManager().saveLocation(map, key, player.getLocation()));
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
        if (args.length == 2 && !List.of("setlobby", "settop", "create").contains(args[0].toLowerCase(Locale.ROOT))) {
            return this.mlgWars.getMapManager().getMaps().stream().map(GameMap::name)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
