package de.fel1x.teamcrimx.crimxpaper.command;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.friends.FriendInfo;
import de.fel1x.teamcrimx.crimxapi.friends.FriendResult;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * {@code /friend <add|remove|accept|deny|jump|msg|list|requests|denyall>}
 */
public class FriendCommand implements TabExecutor {

    private static final int PAGE_SIZE = 8;
    private static final String[] SUB_COMMANDS = {"add", "remove", "accept", "deny", "denyall", "list", "requests", "jump", "msg"};

    private final CrimxAPI api = CrimxAPI.get();

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (args.length == 0) {
            this.sendHelp(player);
            return true;
        }

        UUID uniqueId = player.getUniqueId();
        String subCommand = args[0].toLowerCase(Locale.ROOT);

        switch (subCommand) {
            case "list" -> {
                int page = args.length > 1 ? parsePage(args[1]) : 1;
                Tasks.async(() -> this.sendList(player, this.api.friends().getFriends(uniqueId), page));
            }
            case "requests" -> Tasks.async(() -> {
                List<UUID> requests = this.api.friends().getRequests(uniqueId);
                if (requests.isEmpty()) {
                    player.sendMessage(Messages.info(Prefix.FRIENDS, "Du hast keine offenen Freundschaftsanfragen"));
                    return;
                }
                player.sendMessage(Messages.info(Prefix.FRIENDS, "Offene Freundschaftsanfragen:"));
                requests.forEach(requester -> player.sendMessage(Component.text().append(Prefix.BULLET)
                        .append(this.api.network().getDisplayName(requester)).build()));
            });
            case "denyall" -> Tasks.async(() -> {
                int removed = this.api.friends().denyAllRequests(uniqueId);
                player.sendMessage(removed == 0
                        ? Messages.info(Prefix.FRIENDS, "Du hast keine offenen Freundschaftsanfragen")
                        : Messages.info(Prefix.FRIENDS, Messages.hl(removed), " Freundschaftsanfragen wurden abgelehnt"));
            });
            case "add", "remove", "accept", "deny", "jump", "msg" -> {
                if (args.length < 2 || (subCommand.equals("msg") && args.length < 3)) {
                    this.sendHelp(player);
                    return true;
                }
                String message = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                Tasks.async(() -> this.execute(player, subCommand, args[1], message));
            }
            default -> this.sendHelp(player);
        }
        return true;
    }

    private void execute(Player player, String subCommand, String targetName, String message) {
        UUID uniqueId = player.getUniqueId();
        UUID target = this.api.network().getUniqueId(targetName);
        if (target == null) {
            player.sendMessage(Messages.error(Prefix.FRIENDS, "Dieser Spieler war noch nie auf dem Netzwerk"));
            return;
        }

        FriendResult result = switch (subCommand) {
            case "add" -> this.api.friends().sendRequest(uniqueId, target);
            case "remove" -> this.api.friends().removeFriend(uniqueId, target);
            case "accept" -> this.api.friends().acceptRequest(uniqueId, target);
            case "deny" -> this.api.friends().denyRequest(uniqueId, target);
            case "jump" -> this.api.friends().jumpTo(uniqueId, target, player.hasPermission("crimxapi.friend.forcejump"));
            default -> this.api.friends().sendPrivateMessage(uniqueId, target, message);
        };

        // successful actions are confirmed by the service itself (it also informs the other player)
        String error = switch (result) {
            case SUCCESS -> null;
            case SELF -> "Du kannst nicht mit dir selbst interagieren";
            case ALREADY_FRIENDS -> "Du bist bereits mit diesem Spieler befreundet";
            case NOT_FRIENDS -> "Du bist nicht mit diesem Spieler befreundet";
            case ALREADY_REQUESTED -> "Du hast diesem Spieler bereits eine Freundschaftsanfrage geschickt";
            case NO_REQUEST -> "Du hast keine offene Freundschaftsanfrage von diesem Spieler";
            case TARGET_OFFLINE -> "Dieser Spieler ist nicht online";
            case NOT_ALLOWED -> "Dieser Spieler hat das in seinen Einstellungen deaktiviert";
            case SAME_SERVER -> "Du befindest dich bereits auf dem gleichen Server";
        };
        if (error != null) {
            player.sendMessage(Messages.error(Prefix.FRIENDS, error));
        }
    }

    private void sendList(Player player, List<FriendInfo> friends, int page) {
        if (friends.isEmpty()) {
            player.sendMessage(Messages.info(Prefix.FRIENDS, "Du hast noch keine Freunde. Füge welche mit ",
                    Messages.hl("/friend add <Name>"), " hinzu"));
            return;
        }

        int pages = (friends.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        int current = Math.max(1, Math.min(page, pages));
        player.sendMessage(Messages.info(Prefix.FRIENDS, "Deine Freunde ", Messages.text("(Seite " + current + "/" + pages + ")",
                NamedTextColor.DARK_GRAY)));

        friends.stream().skip((long) (current - 1) * PAGE_SIZE).limit(PAGE_SIZE).forEach(friend -> {
            Component status = friend.online()
                    ? Messages.text("online auf " + friend.serverName(), NamedTextColor.GREEN)
                    : Messages.text("offline", NamedTextColor.RED);
            player.sendMessage(Component.text().append(Prefix.BULLET)
                    .append(this.api.network().getDisplayName(friend.uniqueId()))
                    .append(Prefix.SEPARATOR).append(status).build());
        });
    }

    private void sendHelp(Player player) {
        player.sendMessage(Messages.info(Prefix.FRIENDS, "Nutze ", Messages.hl("/friend"), " mit:"));
        String[][] help = {
                {"add <Name>", "Freundschaftsanfrage senden"},
                {"remove <Name>", "Freundschaft auflösen"},
                {"accept <Name>", "Anfrage annehmen"},
                {"deny <Name>", "Anfrage ablehnen"},
                {"denyall", "Alle Anfragen ablehnen"},
                {"requests", "Offene Anfragen anzeigen"},
                {"list [Seite]", "Freunde anzeigen"},
                {"jump <Name>", "Einem Freund nachspringen"},
                {"msg <Name> <Nachricht>", "Private Nachricht senden"}
        };
        for (String[] entry : help) {
            player.sendMessage(Component.text().append(Prefix.BULLET).append(Messages.hl(entry[0]))
                    .append(Prefix.SEPARATOR).append(Messages.text(entry[1], NamedTextColor.GRAY)).build());
        }
    }

    private static int parsePage(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return switch (args.length) {
            case 1 -> CommandUtil.complete(args[0], SUB_COMMANDS);
            case 2 -> List.of("add", "remove", "accept", "deny", "jump", "msg").contains(args[0].toLowerCase(Locale.ROOT))
                    ? CommandUtil.completePlayers(args[1]) : List.of();
            default -> List.of();
        };
    }
}
