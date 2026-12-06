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
 * {@code /start} shortens the lobby countdown of the own match to ten seconds.
 */
public class StartCommand implements TabExecutor {

    private final MlgWars mlgWars;

    public StartCommand(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        MlgWarsMatch match = sender instanceof Player player ? this.mlgWars.getMatch(player) : null;
        if (match == null) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Du bist in keiner Runde"));
            return true;
        }
        if (!match.getGamestateHandler().isLobbyPhase()) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Das Spiel läuft bereits"));
            return true;
        }
        if (match.getData().getPlayers().size() < 2) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Es werden mindestens zwei Spieler benötigt"));
            return true;
        }
        if (match.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Der Countdown kann nicht mehr verkürzt werden"));
            return true;
        }
        match.forceStart();
        sender.sendMessage(Messages.info(Prefix.MLGWARS, "Der Countdown wurde verkürzt"));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
