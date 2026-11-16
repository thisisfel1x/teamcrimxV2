package de.fel1x.teamcrimx.crimxlobby.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /build [player]} toggles the build mode.
 */
public class BuildCommand implements CommandExecutor {

    private final CrimxLobby plugin;

    public BuildCommand(CrimxLobby plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        Player target = args.length == 1 ? Bukkit.getPlayerExact(args[0]) : sender instanceof Player player ? player : null;
        if (target == null) {
            sender.sendMessage(Messages.error(Prefix.LOBBY, "Spieler nicht gefunden"));
            return true;
        }

        this.plugin.getPlayers().toggleBuild(target);
        if (!target.equals(sender)) {
            sender.sendMessage(Messages.info(Prefix.LOBBY, "Der Baumodus von ", Messages.hl(target.getName()),
                    " wurde umgeschaltet"));
        }
        return true;
    }
}
