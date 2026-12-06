package de.fel1x.teamcrimx.crimxpaper.command;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.party.Party;
import de.fel1x.teamcrimx.crimxapi.party.PartyResult;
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
 * {@code /party <invite|accept|deny|leave|kick|promote|disband|list|chat>}
 */
public class PartyCommand implements TabExecutor {

    private static final String[] SUB_COMMANDS = {"invite", "accept", "deny", "leave", "kick", "promote", "disband", "list", "chat"};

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
            case "leave" -> Tasks.async(() -> this.reply(player, this.api.parties().leave(uniqueId)));
            case "disband" -> Tasks.async(() -> this.reply(player, this.api.parties().disband(uniqueId)));
            case "list" -> Tasks.async(() -> this.sendList(player));
            case "chat" -> {
                if (args.length < 2) {
                    this.sendHelp(player);
                    return true;
                }
                String message = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                Tasks.async(() -> this.reply(player, this.api.parties().chat(uniqueId, message)));
            }
            case "invite", "accept", "deny", "kick", "promote" -> {
                if (args.length != 2) {
                    this.sendHelp(player);
                    return true;
                }
                Tasks.async(() -> {
                    UUID target = this.api.network().getUniqueId(args[1]);
                    if (target == null) {
                        player.sendMessage(Messages.error(Prefix.PARTY, "Dieser Spieler war noch nie auf dem Netzwerk"));
                        return;
                    }
                    this.reply(player, switch (subCommand) {
                        case "invite" -> this.api.parties().invite(uniqueId, target);
                        case "accept" -> this.api.parties().accept(uniqueId, target);
                        case "deny" -> this.api.parties().deny(uniqueId, target);
                        case "kick" -> this.api.parties().kick(uniqueId, target);
                        default -> this.api.parties().promote(uniqueId, target);
                    });
                });
            }
            default -> this.sendHelp(player);
        }
        return true;
    }

    // successful actions are announced to the whole party by the service
    private void reply(Player player, PartyResult result) {
        String error = switch (result) {
            case SUCCESS -> null;
            case SELF -> "Du kannst nicht mit dir selbst interagieren";
            case NOT_IN_PARTY -> "Du bist in keiner Party";
            case NOT_LEADER -> "Das kann nur der Partyleiter";
            case NOT_MEMBER -> "Dieser Spieler ist nicht in deiner Party";
            case TARGET_OFFLINE -> "Dieser Spieler ist nicht online";
            case TARGET_IN_PARTY -> "Dieser Spieler ist bereits in einer Party";
            case ALREADY_INVITED -> "Dieser Spieler wurde bereits eingeladen";
            case ALREADY_IN_PARTY -> "Du bist bereits in einer Party. Verlasse sie mit /party leave";
            case NOT_ALLOWED -> "Dieser Spieler nimmt keine Partyeinladungen an";
            case PARTY_FULL -> "Die Party ist voll";
            case NO_INVITE -> "Du hast keine gültige Einladung von diesem Spieler";
        };
        if (error != null) {
            player.sendMessage(Messages.error(Prefix.PARTY, error));
        }
    }

    private void sendList(Player player) {
        Party party = this.api.parties().getParty(player.getUniqueId());
        if (party == null) {
            player.sendMessage(Messages.error(Prefix.PARTY, "Du bist in keiner Party"));
            return;
        }

        player.sendMessage(Messages.info(Prefix.PARTY, "Mitglieder deiner Party ",
                Messages.text("(" + party.size() + ")", NamedTextColor.DARK_GRAY)));
        for (UUID member : party.members()) {
            String server = this.api.matches().locationOf(member, this.api.network().getServerName(member));
            Component line = Component.text().append(Prefix.BULLET).append(this.api.network().getDisplayName(member))
                    .append(Prefix.SEPARATOR)
                    .append(Messages.text(server != null ? server : "offline", NamedTextColor.GRAY)).build();
            if (party.isLeader(member)) {
                line = line.append(Messages.text(" (Leiter)", NamedTextColor.LIGHT_PURPLE));
            }
            player.sendMessage(line);
        }
    }

    private void sendHelp(Player player) {
        player.sendMessage(Messages.info(Prefix.PARTY, "Nutze ", Messages.hl("/party"), " mit:"));
        String[][] help = {
                {"invite <Name>", "Spieler einladen"},
                {"accept <Name>", "Einladung annehmen"},
                {"deny <Name>", "Einladung ablehnen"},
                {"leave", "Party verlassen"},
                {"kick <Name>", "Spieler aus der Party werfen"},
                {"promote <Name>", "Partyleitung abgeben"},
                {"disband", "Party auflösen"},
                {"list", "Mitglieder anzeigen"},
                {"chat <Nachricht>", "In den Partychat schreiben"}
        };
        for (String[] entry : help) {
            player.sendMessage(Component.text().append(Prefix.BULLET).append(Messages.hl(entry[0]))
                    .append(Prefix.SEPARATOR).append(Messages.text(entry[1], NamedTextColor.GRAY)).build());
        }
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return switch (args.length) {
            case 1 -> CommandUtil.complete(args[0], SUB_COMMANDS);
            case 2 -> List.of("invite", "accept", "deny", "kick", "promote").contains(args[0].toLowerCase(Locale.ROOT))
                    ? CommandUtil.completePlayers(args[1]) : List.of();
            default -> List.of();
        };
    }
}
