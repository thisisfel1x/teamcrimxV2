package de.fel1x.teamcrimx.forceitembattle.command;

import de.fel1x.teamcrimx.crimxpaper.game.TestRound;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.timer.LobbyTimer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /start} shortens the countdown to ten seconds - also with a single player, e.g. to test a custom size.
 */
public class StartCommand implements TabExecutor {

    private final ForceItemBattle plugin;

    public StartCommand(ForceItemBattle plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!this.plugin.getGamestate().isLobbyPhase() || !this.plugin.isPlayable()) {
            sender.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Das Spiel kann gerade nicht gestartet werden"));
            return true;
        }
        if (this.plugin.getGame().getPlaying().isEmpty()) {
            sender.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Es sind keine Spieler online"));
            return true;
        }
        if (this.plugin.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS) {
            sender.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Der Countdown kann nicht mehr verkürzt werden"));
            return true;
        }
        // a forced round needs a single player, "/start test" does the same as in the other games
        this.plugin.forceStart();
        sender.sendMessage(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Der Countdown wurde verkürzt"));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission(TestRound.permission("forceitembattle"))
                && TestRound.ARGUMENT.startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) {
            return List.of(TestRound.ARGUMENT);
        }
        return List.of();
    }
}
