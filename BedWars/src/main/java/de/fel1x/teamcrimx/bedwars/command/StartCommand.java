package de.fel1x.teamcrimx.bedwars.command;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.timer.LobbyTimer;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /start} shortens the countdown of the own match to ten seconds.
 */
public class StartCommand implements TabExecutor {

    private final BedWars bedWars;

    public StartCommand(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        BedWarsMatch match = sender instanceof Player player ? this.bedWars.getMatch(player) : null;
        if (match == null || !match.getGamestate().isLobbyPhase() || !match.isPlayable()) {
            sender.sendMessage(Messages.error(BedWars.PREFIX, "Das Spiel kann gerade nicht gestartet werden"));
            return true;
        }
        if (match.getGame().getLobbyPlayers().size() < 2) {
            sender.sendMessage(Messages.error(BedWars.PREFIX, "Es werden mindestens zwei Spieler benötigt"));
            return true;
        }
        if (match.getTimer() instanceof LobbyTimer lobbyTimer && lobbyTimer.getCountdown() <= LobbyTimer.FULL_COUNTDOWN) {
            sender.sendMessage(Messages.error(BedWars.PREFIX, "Der Countdown kann nicht mehr verkürzt werden"));
            return true;
        }
        match.forceStart();
        sender.sendMessage(Messages.info(BedWars.PREFIX, "Der Countdown wurde verkürzt"));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
