package de.fel1x.teamcrimx.bedwars.command;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.timer.LobbyTimer;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.TestRound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /start} shortens the countdown of the own match to ten seconds; {@code /start test}
 * starts a test round, which needs a single player ({@code bedwars.start.test}).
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
        boolean test = args.length > 0 && args[0].equalsIgnoreCase(TestRound.ARGUMENT);
        if (test && !sender.hasPermission(TestRound.permission("bedwars"))) {
            sender.sendMessage(Messages.error(BedWars.PREFIX, "Du darfst keine Testrunden starten"));
            return true;
        }
        if (!test && match.getGame().getLobbyPlayers().size() < 2) {
            sender.sendMessage(Messages.error(BedWars.PREFIX, "Es werden mindestens zwei Spieler benötigt"));
            return true;
        }
        if (match.getTimer() instanceof LobbyTimer lobbyTimer && lobbyTimer.getCountdown() <= LobbyTimer.FULL_COUNTDOWN) {
            sender.sendMessage(Messages.error(BedWars.PREFIX, "Der Countdown kann nicht mehr verkürzt werden"));
            return true;
        }
        match.forceStart(test);
        sender.sendMessage(test
                ? Messages.info(BedWars.PREFIX, "Die ", Messages.hl("Testrunde"), " startet gleich")
                : Messages.info(BedWars.PREFIX, "Der Countdown wurde verkürzt"));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission(TestRound.permission("bedwars"))
                && TestRound.ARGUMENT.startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) {
            return List.of(TestRound.ARGUMENT);
        }
        return List.of();
    }
}
