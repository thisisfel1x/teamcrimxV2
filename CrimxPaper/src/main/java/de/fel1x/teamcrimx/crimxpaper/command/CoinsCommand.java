package de.fel1x.teamcrimx.crimxpaper.command;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * {@code /coins} shows the own balance, {@code /coins <get|add|remove|set> <player> [amount]}
 * manages the balance of any player who has been on the network (permission {@code crimxapi.coins}).
 */
public class CoinsCommand implements TabExecutor {

    private static final String PERMISSION = "crimxapi.coins";

    private final CrimxAPI api = CrimxAPI.get();

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0 || !sender.hasPermission(PERMISSION)) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(Messages.error(Prefix.COINS, "Nutzung: /coins <get|add|remove|set> <Spieler> [Anzahl]"));
                return true;
            }
            UUID uniqueId = player.getUniqueId();
            Tasks.async(() -> this.api.coins().get(uniqueId), coins -> player.sendMessage(
                    Messages.info(Prefix.COINS, "Du besitzt momentan ", Messages.hl(coins + " Coins"))));
            return true;
        }

        String operation = args[0].toLowerCase(Locale.ROOT);
        boolean needsAmount = !operation.equals("get");
        if (!List.of("get", "add", "remove", "set").contains(operation) || args.length != (needsAmount ? 3 : 2)) {
            sender.sendMessage(Messages.error(Prefix.COINS, "Nutzung: /coins <get|add|remove|set> <Spieler> [Anzahl]"));
            return true;
        }

        int amount = 0;
        if (needsAmount) {
            try {
                amount = Integer.parseInt(args[2]);
            } catch (NumberFormatException ignored) {
                amount = -1;
            }
            if (amount < 0) {
                sender.sendMessage(Messages.error(Prefix.COINS, "Bitte gib eine positive Zahl an"));
                return true;
            }
        }

        String targetName = args[1];
        int finalAmount = amount;
        Tasks.async(() -> {
            UUID target = this.api.network().getUniqueId(targetName);
            if (target == null) {
                sender.sendMessage(Messages.error(Prefix.COINS, "Dieser Spieler war noch nie auf dem Netzwerk"));
                return;
            }

            OptionalInt balance = switch (operation) {
                case "add" -> this.api.coins().add(target, finalAmount);
                case "remove" -> this.api.coins().removeUpTo(target, finalAmount);
                case "set" -> this.api.coins().set(target, finalAmount);
                default -> OptionalInt.of(this.api.coins().get(target));
            };
            if (balance.isEmpty()) {
                sender.sendMessage(Messages.error(Prefix.COINS, "Für diesen Spieler existieren keine Nutzerdaten"));
                return;
            }

            sender.sendMessage(Messages.info(Prefix.COINS, this.api.network().getDisplayName(target), " besitzt ",
                    Messages.hl(balance.getAsInt() + " Coins")));
        });
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            return List.of();
        }
        return switch (args.length) {
            case 1 -> CommandUtil.complete(args[0], "get", "add", "remove", "set");
            case 2 -> CommandUtil.completePlayers(args[1]);
            default -> List.of();
        };
    }
}
