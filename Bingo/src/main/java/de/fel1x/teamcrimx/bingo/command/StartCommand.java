package de.fel1x.teamcrimx.bingo.command;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.timer.LobbyTimer;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /start} shortens the countdown to ten seconds.
 */
public class StartCommand implements CommandExecutor {

    private final Bingo bingo;

    public StartCommand(Bingo bingo) {
        this.bingo = bingo;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!this.bingo.getGamestate().isLobbyPhase() || !this.bingo.isPlayable()) {
            sender.sendMessage(Messages.error(Prefix.BINGO, "Das Spiel kann gerade nicht gestartet werden"));
            return true;
        }
        if (this.bingo.getGame().getPlayers().size() < 2) {
            sender.sendMessage(Messages.error(Prefix.BINGO, "Es werden mindestens zwei Spieler benötigt"));
            return true;
        }
        if (this.bingo.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS) {
            sender.sendMessage(Messages.error(Prefix.BINGO, "Der Countdown kann nicht mehr verkürzt werden"));
            return true;
        }
        this.bingo.forceStart();
        sender.sendMessage(Messages.info(Prefix.BINGO, "Der Countdown wurde verkürzt"));
        return true;
    }
}
