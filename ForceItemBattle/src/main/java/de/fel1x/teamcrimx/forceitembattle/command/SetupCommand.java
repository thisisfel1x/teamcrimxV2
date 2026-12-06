package de.fel1x.teamcrimx.forceitembattle.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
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
 * The lobby must be in a world of its own (not the game world). Changes take effect after a restart.
 */
public class SetupCommand implements TabExecutor {

    private final ForceItemBattle plugin;

    public SetupCommand(ForceItemBattle plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (args.length == 0) {
            this.plugin.setInSetup(!this.plugin.isInSetup());
            player.sendMessage(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Der Setup-Modus ist nun ",
                    Messages.hl(this.plugin.isInSetup() ? "aktiviert" : "deaktiviert")));
            return true;
        }
        if (!this.plugin.isInSetup()) {
            player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Aktiviere zuerst den Setup-Modus mit /setup"));
            return true;
        }

        String key = switch (args[0].toLowerCase(Locale.ROOT)) {
            case "setlobby" -> "lobby";
            case "settop" -> args.length == 2 && List.of("1", "2", "3").contains(args[1]) ? "TOP" + args[1] : null;
            default -> null;
        };
        if (key == null) {
            player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Nutzung: /setup <setlobby|settop 1-3>"));
            return true;
        }
        if (player.getWorld().equals(this.plugin.getGameWorld())) {
            player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Die Wartelobby muss in einer eigenen Welt liegen, nicht in der Spielwelt"));
            return true;
        }

        if (this.plugin.getWaitingLobby().saveLocation(key, player.getLocation())) {
            player.sendMessage(Messages.info(Prefix.FORCE_ITEM_BATTLE, Messages.hl(key), " wurde gesetzt"));
        } else {
            player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Die Position konnte nicht gespeichert werden"));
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
