package de.fel1x.teamcrimx.crimxlobby.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.spawn.Spawn;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * {@code /setup <position>} stores the current location as lobby position.
 */
public class SetupCommand implements TabExecutor {

    private final CrimxLobby plugin;

    public SetupCommand(CrimxLobby plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }

        Spawn spawn = null;
        if (args.length == 1) {
            try {
                spawn = Spawn.valueOf(args[0].toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // handled below
            }
        }
        if (spawn == null) {
            player.sendMessage(Messages.error(Prefix.LOBBY, "Mögliche Positionen: ",
                    Messages.hl(String.join(", ", Arrays.stream(Spawn.values()).map(Enum::name).toList()))));
            return true;
        }

        if (this.plugin.getSpawnManager().save(spawn, player.getLocation())) {
            player.sendMessage(Messages.info(Prefix.LOBBY, "Die Position ", Messages.hl(spawn.name()),
                    " wurde gesetzt. NPCs erscheinen nach einem Neustart"));
        } else {
            player.sendMessage(Messages.error(Prefix.LOBBY, "Die Position konnte nicht gespeichert werden"));
        }
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String typed = args[0].toUpperCase(Locale.ROOT);
        return Arrays.stream(Spawn.values()).map(Enum::name).filter(name -> name.startsWith(typed)).toList();
    }
}
