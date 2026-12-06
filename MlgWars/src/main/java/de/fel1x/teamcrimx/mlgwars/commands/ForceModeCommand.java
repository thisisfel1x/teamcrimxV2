package de.fel1x.teamcrimx.mlgwars.commands;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.inventories.GameTypeVoteInventory.ImplementedMode;
import de.fel1x.teamcrimx.mlgwars.timer.LobbyTimer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * {@code /forcemode <mode>} overrules the mode vote of the own solo match.
 */
public class ForceModeCommand implements TabExecutor {

    private final MlgWars mlgWars;

    public ForceModeCommand(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        MlgWarsMatch match = sender instanceof Player player ? this.mlgWars.getMatch(player) : null;
        if (match == null) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Du bist in keiner Runde"));
            return true;
        }
        if (match.getTeamSize() != 1) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Spielmodi gibt es nur in Solo-Runden"));
            return true;
        }

        ImplementedMode mode = null;
        if (args.length == 1) {
            try {
                mode = ImplementedMode.valueOf(args[0].toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // handled below
            }
        }
        if (mode == null) {
            sender.sendMessage(Messages.info(Prefix.MLGWARS, "Verfügbare Modi: ",
                    Messages.hl(String.join(", ", Arrays.stream(ImplementedMode.values()).map(Enum::name).toList()))));
            return true;
        }
        if (!match.getGamestateHandler().isLobbyPhase() || match.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Der Modus kann nicht mehr geändert werden"));
            return true;
        }

        match.setForcedMode(mode);
        sender.sendMessage(Messages.info(Prefix.MLGWARS, "Folgender Modus wird gespielt: ", mode.getDisplayName()));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String typed = args[0].toUpperCase(Locale.ROOT);
        return Arrays.stream(ImplementedMode.values()).map(Enum::name).filter(name -> name.startsWith(typed)).toList();
    }
}
