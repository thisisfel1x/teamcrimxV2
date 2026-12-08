package de.fel1x.teamcrimx.keksturm.command;

import de.fel1x.teamcrimx.crimxpaper.game.TestRound;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.timer.LobbyTimer;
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

    private final Keksturm plugin;

    public StartCommand(Keksturm plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        KtMatch match = sender instanceof Player player ? this.plugin.getMatch(player) : null;
        if (match == null || !match.isPlayable() || !match.getGamestate().isLobbyPhase()) {
            sender.sendMessage(Messages.error(Keksturm.PREFIX, "Das Spiel kann gerade nicht gestartet werden"));
            return true;
        }
        boolean test = args.length > 0 && args[0].equalsIgnoreCase(TestRound.ARGUMENT);
        if (test && !sender.hasPermission(TestRound.permission("keksturm"))) {
            sender.sendMessage(Messages.error(Keksturm.PREFIX, "Du darfst keine Testrunden starten"));
            return true;
        }
        if (!test && match.getGame().getLobbyCount() < 2) {
            sender.sendMessage(Messages.error(Keksturm.PREFIX, "Es werden mindestens zwei Spieler benötigt"));
            return true;
        }
        if (match.getTimer() instanceof LobbyTimer lobbyTimer && lobbyTimer.getCountdown() <= LobbyTimer.FULL_COUNTDOWN) {
            sender.sendMessage(Messages.error(Keksturm.PREFIX, "Der Countdown kann nicht mehr verkürzt werden"));
            return true;
        }
        match.forceStart(test);
        sender.sendMessage(test
                ? Messages.info(Keksturm.PREFIX, "Die ", Messages.hl("Testrunde"), " startet gleich")
                : Messages.info(Keksturm.PREFIX, "Der Countdown wurde verkürzt"));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission(TestRound.permission("keksturm"))
                && TestRound.ARGUMENT.startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) {
            return List.of(TestRound.ARGUMENT);
        }
        return List.of();
    }
}
