package de.fel1x.teamcrimx.crimxpaper.command;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.clan.Clan;
import de.fel1x.teamcrimx.crimxapi.clan.ClanResult;
import de.fel1x.teamcrimx.crimxapi.clan.ClanService;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.event.ClanUpdateEvent;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * {@code /clan <create|invite|join|leave|kick|info|invites|deleteinvites>}
 */
public class ClanCommand implements TabExecutor {

    private static final String[] SUB_COMMANDS = {"create", "invite", "join", "leave", "kick", "info", "invites", "deleteinvites"};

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
            case "create" -> {
                if (args.length != 3) {
                    this.sendHelp(player);
                    return true;
                }
                Tasks.async(() -> {
                    ClanResult result = this.api.clans().create(uniqueId, args[1], args[2]);
                    if (result.isSuccess()) {
                        player.sendMessage(Messages.info(Prefix.CLAN, "Der Clan ", Messages.hl(args[1]), " wurde erstellt"));
                    }
                    this.reply(player, result);
                });
            }
            case "leave" -> Tasks.async(() -> {
                ClanResult result = this.api.clans().leave(uniqueId);
                if (result.isSuccess()) {
                    player.sendMessage(Messages.info(Prefix.CLAN, "Du hast den Clan verlassen"));
                }
                this.reply(player, result);
            });
            case "info" -> Tasks.async(() -> this.sendInfo(player));
            case "invites" -> Tasks.async(() -> {
                List<Clan> invites = this.api.clans().getInvites(uniqueId);
                if (invites.isEmpty()) {
                    player.sendMessage(Messages.info(Prefix.CLAN, "Du hast keine offenen Claneinladungen"));
                    return;
                }
                player.sendMessage(Messages.info(Prefix.CLAN, "Offene Claneinladungen:"));
                invites.forEach(clan -> player.sendMessage(Component.text().append(Prefix.BULLET)
                        .append(ClanService.describe(clan)).build()));
            });
            case "deleteinvites" -> Tasks.async(() -> {
                int removed = this.api.clans().deleteAllInvites(uniqueId);
                player.sendMessage(Messages.info(Prefix.CLAN, Messages.hl(removed), " Claneinladungen wurden gelöscht"));
            });
            case "join" -> {
                if (args.length != 2) {
                    this.sendHelp(player);
                    return true;
                }
                Tasks.async(() -> {
                    Clan clan = this.api.clans().getClanByTag(args[1]);
                    this.reply(player, clan == null ? ClanResult.NO_INVITE : this.api.clans().join(uniqueId, clan.id()));
                });
            }
            case "invite", "kick" -> {
                if (args.length != 2) {
                    this.sendHelp(player);
                    return true;
                }
                Tasks.async(() -> {
                    UUID target = this.api.network().getUniqueId(args[1]);
                    if (target == null) {
                        player.sendMessage(Messages.error(Prefix.CLAN, "Dieser Spieler war noch nie auf dem Netzwerk"));
                        return;
                    }
                    ClanResult result = subCommand.equals("invite")
                            ? this.api.clans().invite(uniqueId, target) : this.api.clans().kick(uniqueId, target);
                    if (result.isSuccess() && subCommand.equals("invite")) {
                        player.sendMessage(Messages.info(Prefix.CLAN, this.api.network().getDisplayName(target),
                                " wurde in den Clan eingeladen"));
                    }
                    this.reply(player, result);
                });
            }
            default -> this.sendHelp(player);
        }
        return true;
    }

    private void reply(Player player, ClanResult result) {
        String error = switch (result) {
            case SUCCESS -> null;
            case SELF -> "Du kannst nicht mit dir selbst interagieren";
            case ALREADY_IN_CLAN -> "Du bist bereits in einem Clan";
            case NOT_IN_CLAN -> "Du bist in keinem Clan";
            case NOT_OWNER -> "Das kann nur der Clanbesitzer";
            case NOT_MEMBER -> "Dieser Spieler ist nicht in deinem Clan";
            case TAG_TAKEN -> "Ein Clan mit diesem Tag existiert bereits";
            case INVALID_NAME -> "Name: 3-16 Zeichen, Tag: 2-5 Zeichen (nur Buchstaben und Zahlen)";
            case TARGET_IN_CLAN -> "Dieser Spieler ist bereits in einem Clan";
            case ALREADY_INVITED -> "Dieser Spieler wurde bereits eingeladen";
            case NOT_ALLOWED -> "Dieser Spieler nimmt keine Claneinladungen an";
            case NO_INVITE -> "Du hast keine Einladung in diesen Clan";
        };
        if (error != null) {
            player.sendMessage(Messages.error(Prefix.CLAN, error));
            return;
        }
        // clan membership is displayed in scoreboards and chat - let the server refresh it
        Tasks.sync(() -> Bukkit.getPluginManager().callEvent(new ClanUpdateEvent(player)));
    }

    private void sendInfo(Player player) {
        Clan clan = this.api.clans().getClanOf(player.getUniqueId());
        if (clan == null) {
            player.sendMessage(Messages.error(Prefix.CLAN, "Du bist in keinem Clan"));
            return;
        }

        player.sendMessage(Messages.info(Prefix.CLAN, "Clan ", ClanService.describe(clan), " ",
                Messages.text("(" + clan.members().size() + " Mitglieder)", NamedTextColor.DARK_GRAY)));
        for (UUID member : clan.members()) {
            Component line = Component.text().append(Prefix.BULLET).append(this.api.network().getDisplayName(member)).build();
            if (clan.isOwner(member)) {
                line = line.append(Messages.text(" (Besitzer)", NamedTextColor.DARK_RED));
            }
            player.sendMessage(line);
        }
    }

    private void sendHelp(Player player) {
        player.sendMessage(Messages.info(Prefix.CLAN, "Nutze ", Messages.hl("/clan"), " mit:"));
        String[][] help = {
                {"create <Name> <Tag>", "Clan erstellen"},
                {"invite <Name>", "Spieler einladen"},
                {"join <Tag>", "Einladung annehmen"},
                {"leave", "Clan verlassen (Besitzer: Clan auflösen)"},
                {"kick <Name>", "Spieler aus dem Clan werfen"},
                {"info", "Informationen und Mitglieder anzeigen"},
                {"invites", "Offene Einladungen anzeigen"},
                {"deleteinvites", "Alle Einladungen löschen"}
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
            case 2 -> List.of("invite", "kick").contains(args[0].toLowerCase(Locale.ROOT))
                    ? CommandUtil.completePlayers(args[1]) : List.of();
            default -> List.of();
        };
    }
}
