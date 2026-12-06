package de.fel1x.teamcrimx.mlgwars.commands;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.timer.LobbyTimer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /multiplier <1-20>} multiplies the kit items of the own match.
 */
public class ItemMultiplierCommand implements TabExecutor {

    private static final List<String> SUGGESTIONS = List.of("1", "2", "5", "10", "20");

    private final MlgWars mlgWars;

    public ItemMultiplierCommand(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        MlgWarsMatch match = sender instanceof Player player ? this.mlgWars.getMatch(player) : null;
        if (match == null) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Du bist in keiner Runde"));
            return true;
        }
        int multiplier = -1;
        if (args.length == 1) {
            try {
                multiplier = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
                // handled below
            }
        }
        if (multiplier < 1 || multiplier > 20) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Bitte gib eine Zahl zwischen 1 und 20 an"));
            return true;
        }
        if (!match.getGamestateHandler().isLobbyPhase() || match.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Der Multiplier kann nicht mehr gesetzt werden"));
            return true;
        }
        match.setItemMultiplier(multiplier);
        sender.sendMessage(Messages.info(Prefix.MLGWARS, "Der Multiplier wurde auf ", Messages.hl(multiplier), " gesetzt"));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return args.length == 1 ? SUGGESTIONS.stream().filter(value -> value.startsWith(args[0])).toList() : List.of();
    }
}
