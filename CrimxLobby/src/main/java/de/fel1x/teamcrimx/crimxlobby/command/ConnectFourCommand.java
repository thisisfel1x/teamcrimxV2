package de.fel1x.teamcrimx.crimxlobby.command;

import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * {@code /connectfour accept <uuid>} - the click action of an invitation.
 */
public class ConnectFourCommand implements CommandExecutor {

    private final CrimxLobby plugin;

    public ConnectFourCommand(CrimxLobby plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player) || args.length != 2 || !args[0].equalsIgnoreCase("accept")) {
            return true;
        }
        try {
            this.plugin.getConnectFour().accept(player, UUID.fromString(args[1]));
        } catch (IllegalArgumentException ignored) {
            // not a uuid - somebody typed the command by hand
        }
        return true;
    }
}
