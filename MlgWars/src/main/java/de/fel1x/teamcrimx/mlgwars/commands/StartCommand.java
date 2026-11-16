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
 * {@code /start} shortens the lobby countdown to ten seconds.
 */
public class StartCommand implements CommandExecutor {

    private final MlgWars mlgWars;

    public StartCommand(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!this.mlgWars.getGamestateHandler().isLobbyPhase()) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Das Spiel läuft bereits"));
            return true;
        }
        if (!this.mlgWars.isPlayable()) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Der Server ist im Setup oder hat keine Map"));
            return true;
        }
        if (this.mlgWars.getData().getPlayers().size() < 2) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Es werden mindestens zwei Spieler benötigt"));
            return true;
        }
        if (this.mlgWars.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS) {
            sender.sendMessage(Messages.error(Prefix.MLGWARS, "Der Countdown kann nicht mehr verkürzt werden"));
            return true;
        }

        this.mlgWars.forceStart();
        sender.sendMessage(Messages.info(Prefix.MLGWARS, "Der Countdown wurde verkürzt"));
        return true;
    }
}
