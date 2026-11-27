package de.fel1x.teamcrimx.bingo.command;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/**
 * Setup of the waiting lobby. {@code /setup} toggles the setup mode.
 * <pre>
 * /setup setlobby
 * /setup settop &lt;1-3&gt;
 * </pre>
 * Changes take effect after a restart.
 */
public class SetupCommand implements TabExecutor {

    private final Bingo bingo;

    public SetupCommand(Bingo bingo) {
        this.bingo = bingo;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (args.length == 0) {
            this.bingo.setInSetup(!this.bingo.isInSetup());
            player.sendMessage(Messages.info(Prefix.BINGO, "Der Setup-Modus ist nun ",
                    Messages.hl(this.bingo.isInSetup() ? "aktiviert" : "deaktiviert")));
            return true;
        }
        if (!this.bingo.isInSetup()) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Aktiviere zuerst den Setup-Modus mit /setup"));
            return true;
        }

        String key = switch (args[0].toLowerCase(Locale.ROOT)) {
            case "setlobby" -> "lobby";
            case "settop" -> args.length == 2 && List.of("1", "2", "3").contains(args[1]) ? "TOP" + args[1] : null;
            default -> null;
        };
        if (key == null) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Nutzung: /setup <setlobby|settop 1-3>"));
            return true;
        }

        if (this.bingo.getWaitingLobby().saveLocation(key, player.getLocation())) {
            player.sendMessage(Messages.info(Prefix.BINGO, Messages.hl(key), " wurde gesetzt"));
        } else {
            player.sendMessage(Messages.error(Prefix.BINGO, "Die Position konnte nicht gespeichert werden"));
        }
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("setlobby", "settop").stream().filter(sub -> sub.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        return args.length == 2 && args[0].equalsIgnoreCase("settop") ? List.of("1", "2", "3") : List.of();
    }
}
