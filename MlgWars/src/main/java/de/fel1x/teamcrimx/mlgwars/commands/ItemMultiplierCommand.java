package de.fel1x.teamcrimx.mlgwars.commands;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.timer.LobbyTimer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /multiplier <1-20>} multiplies the kit items of the next round.
 */
public class ItemMultiplierCommand implements CommandExecutor {

    private final MlgWars mlgWars;

    public ItemMultiplierCommand(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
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
        if (!this.mlgWars.getGamestateHandler().isLobbyPhase() || this.mlgWars.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Der Multiplier kann nicht mehr gesetzt werden"));
            return true;
        }

        this.mlgWars.setItemMultiplier(multiplier);
        sender.sendMessage(Messages.info(Prefix.MLGWARS, "Der Multiplier wurde auf ", Messages.hl(multiplier), " gesetzt"));
        return true;
    }
}
