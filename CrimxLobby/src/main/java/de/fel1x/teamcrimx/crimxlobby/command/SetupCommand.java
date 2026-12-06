package de.fel1x.teamcrimx.crimxlobby.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.setup.LobbySetup;
import de.fel1x.teamcrimx.crimxlobby.spawn.Spawn;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * {@code /setup} opens the setup menu of the lobby. Shortcuts:
 * {@code /setup <position>}, {@code /setup tp|remove <position>}, {@code /setup markers},
 * {@code /setup check}, {@code /setup npcs}.
 */
public class SetupCommand implements TabExecutor {

    private static final List<String> ACTIONS = List.of("tp", "remove", "markers", "check", "npcs");

    private final CrimxLobby plugin;

    public SetupCommand(CrimxLobby plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Messages.error(Prefix.LOBBY, "Nur Spieler können die Lobby einrichten"));
            return true;
        }
        LobbySetup setup = this.plugin.getLobbySetup();
        if (args.length == 0) {
            setup.open(player);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "markers" -> setup.toggleMarkers(player);
            case "check" -> setup.check(player);
            case "npcs" -> setup.respawnNpcs(player);
            case "tp", "remove" -> {
                Spawn spawn = args.length > 1 ? LobbySetup.parse(args[1]) : null;
                if (spawn == null) {
                    this.usage(player);
                } else if (args[0].equalsIgnoreCase("tp")) {
                    setup.teleport(player, spawn);
                } else {
                    setup.remove(player, spawn);
                }
            }
            default -> {
                Spawn spawn = LobbySetup.parse(args[0]);
                if (spawn == null) {
                    this.usage(player);
                } else {
                    setup.set(player, spawn);
                }
            }
        }
        return true;
    }

    private void usage(Player player) {
        player.sendMessage(Messages.error(Prefix.LOBBY, "Nutzung: /setup [position | tp <position> | remove <position> | markers | check | npcs]"));
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return filter(Stream.concat(ACTIONS.stream(), Arrays.stream(Spawn.values()).map(Enum::name)), args[0]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("tp") || args[0].equalsIgnoreCase("remove"))) {
            return filter(Arrays.stream(Spawn.values()).map(Enum::name), args[1]);
        }
        return List.of();
    }

    private static List<String> filter(Stream<String> values, String typed) {
        String lower = typed.toLowerCase(Locale.ROOT);
        return values.filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
