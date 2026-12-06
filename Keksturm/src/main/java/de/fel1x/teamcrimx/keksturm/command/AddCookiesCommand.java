package de.fel1x.teamcrimx.keksturm.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/**
 * {@code /addcookies <Anzahl> [Spieler]} gives cookies during the round, for tests.
 */
public class AddCookiesCommand implements TabExecutor {

    private static final int MAX_AMOUNT = 10_000;

    private final Keksturm plugin;

    public AddCookiesCommand(Keksturm plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        int amount;
        try {
            amount = args.length >= 1 ? Integer.parseInt(args[0]) : -1;
        } catch (NumberFormatException exception) {
            amount = -1;
        }
        if (amount <= 0 || amount > MAX_AMOUNT || args.length > 2) {
            sender.sendMessage(Messages.error(Keksturm.PREFIX, "Nutzung: /addcookies <1-" + MAX_AMOUNT + "> [Spieler]"));
            return true;
        }
        Player target = args.length == 2 ? Bukkit.getPlayerExact(args[1]) : sender instanceof Player player ? player : null;
        if (target == null) {
            sender.sendMessage(Messages.error(Keksturm.PREFIX, "Der Spieler ist nicht online"));
            return true;
        }
        KtMatch match = this.plugin.getMatch(target);
        if (match == null || match.getGamestate() != Gamestate.INGAME) {
            sender.sendMessage(Messages.error(Keksturm.PREFIX, "Cookies gibt es nur während der Runde"));
            return true;
        }
        CookieItems.giveCookies(target, amount);
        sender.sendMessage(Messages.success(Keksturm.PREFIX, target.getName(), " hat ", Messages.hl(amount + " Cookies"), " erhalten"));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("64", "500", "1000");
        }
        if (args.length == 2) {
            String input = args[1].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(name -> name.toLowerCase(Locale.ROOT).startsWith(input)).toList();
        }
        return List.of();
    }
}
