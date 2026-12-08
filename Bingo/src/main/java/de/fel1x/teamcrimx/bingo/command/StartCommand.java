package de.fel1x.teamcrimx.bingo.command;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.timer.LobbyTimer;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.TestRound;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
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

    private final Bingo bingo;

    public StartCommand(Bingo bingo) {
        this.bingo = bingo;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        BingoMatch match = this.bingo.getMatch(player);
        if (match == null || !match.getGamestate().isLobbyPhase() || !match.isPlayable()) {
            sender.sendMessage(Messages.error(Prefix.BINGO, "Das Spiel kann gerade nicht gestartet werden"));
            return true;
        }
        boolean test = args.length > 0 && args[0].equalsIgnoreCase(TestRound.ARGUMENT);
        if (test && !sender.hasPermission(TestRound.permission("bingo"))) {
            sender.sendMessage(Messages.error(Prefix.BINGO, "Du darfst keine Testrunden starten"));
            return true;
        }
        if (!test && match.getGame().getPlayers().size() < 2) {
            sender.sendMessage(Messages.error(Prefix.BINGO, "Es werden mindestens zwei Spieler benötigt"));
            return true;
        }
        if (match.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS) {
            sender.sendMessage(Messages.error(Prefix.BINGO, "Der Countdown kann nicht mehr verkürzt werden"));
            return true;
        }
        match.forceStart(test);
        sender.sendMessage(test
                ? Messages.info(Prefix.BINGO, "Die ", Messages.hl("Testrunde"), " startet gleich")
                : Messages.info(Prefix.BINGO, "Der Countdown wurde verkürzt"));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission(TestRound.permission("bingo"))
                && TestRound.ARGUMENT.startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) {
            return List.of(TestRound.ARGUMENT);
        }
        return List.of();
    }
}
