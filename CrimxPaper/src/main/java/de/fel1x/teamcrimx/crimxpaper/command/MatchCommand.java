package de.fel1x.teamcrimx.crimxpaper.command;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.match.MatchRole;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.match.GameMatch;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchLobbies;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchManager;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * {@code /match} - the matches of this server (permission {@code crimxapi.match.admin}):
 * {@code list}, {@code tp <id>}, {@code max <n>}, {@code drain}, {@code lobby import}.
 */
public final class MatchCommand implements TabExecutor {

    public static final Component PREFIX = Prefix.of("Matches", NamedTextColor.DARK_AQUA);

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String @NotNull [] args) {
        MatchManager<?> manager = MatchManager.current();
        if (manager == null) {
            sender.sendMessage(Messages.error(PREFIX, "Dieser Server spielt keine Matches"));
            return true;
        }
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "list";
        switch (sub) {
            case "list" -> this.list(sender, manager);
            case "tp" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Messages.error(PREFIX, "Nur Spieler können zuschauen"));
                } else if (args.length < 2) {
                    sender.sendMessage(Messages.error(PREFIX, "Benutze ", Messages.hl("/match tp <Match>")));
                } else {
                    this.teleport(player, manager, args[1]);
                }
            }
            case "max" -> this.max(sender, manager, args);
            case "drain" -> {
                if (manager.isDraining()) {
                    sender.sendMessage(Messages.error(PREFIX, "Der Server nimmt bereits keine neuen Matches mehr an"));
                    return true;
                }
                manager.drain();
                sender.sendMessage(Messages.success(PREFIX, "Keine neuen Matches mehr, der Server stoppt nach dem letzten"));
            }
            case "lobby" -> this.importLobby(sender, manager, args);
            default -> this.help(sender);
        }
        return true;
    }

    private void list(CommandSender sender, MatchManager<?> manager) {
        sender.sendMessage(Messages.info(PREFIX, Messages.hl(manager.matches().size() + "/" + manager.settings().max()), " Matches",
                Prefix.SEPARATOR, "Frei ", Messages.hl(String.valueOf(manager.capacity())),
                Prefix.SEPARATOR, "Erstellt ", Messages.hl(String.valueOf(manager.createdCount())),
                manager.isDraining() ? Messages.text(" (stoppt)", NamedTextColor.RED) : Component.empty()));
        for (GameMatch match : manager.matches()) {
            Component line = Component.text().append(Prefix.BULLET)
                    .append(Messages.join(NamedTextColor.GRAY, Messages.hl(match.id()), Prefix.SEPARATOR, match.state().name(),
                            Prefix.SEPARATOR, match.players().size() + "/" + match.maxPlayers() + " Spieler, "
                                    + match.spectators().size() + " Zuschauer",
                            Prefix.SEPARATOR, match.mapName() != null ? match.mapName() : "-"))
                    .clickEvent(ClickEvent.runCommand("/match tp " + match.id()))
                    .hoverEvent(HoverEvent.showText(Messages.text("Klicke zum Zuschauen", NamedTextColor.GRAY)))
                    .build();
            sender.sendMessage(line);
        }
    }

    private void teleport(Player player, MatchManager<?> manager, String id) {
        GameMatch match = manager.byId(id);
        if (match == null) {
            player.sendMessage(Messages.error(PREFIX, "Das Match ", Messages.hl(id), " gibt es auf diesem Server nicht"));
            return;
        }
        moveUnchecked(manager, player, match);
        player.sendMessage(Messages.success(PREFIX, "Du schaust ", Messages.hl(match.id()), " zu"));
    }

    @SuppressWarnings("unchecked")
    private static <M extends GameMatch> void moveUnchecked(MatchManager<M> manager, Player player, GameMatch match) {
        manager.move(player, (M) match, MatchRole.SPECTATE);
    }

    private void max(CommandSender sender, MatchManager<?> manager, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Messages.info(PREFIX, "Höchstens ", Messages.hl(manager.settings().max() + " Matches"), " gleichzeitig"));
            return;
        }
        int max;
        try {
            max = Integer.parseInt(args[1]);
        } catch (NumberFormatException exception) {
            max = 0;
        }
        if (max < 1 || max > 32) {
            sender.sendMessage(Messages.error(PREFIX, "Gib eine Zahl von 1 bis 32 an"));
            return;
        }
        manager.settings().setMax(max);
        manager.publishSoon();
        sender.sendMessage(Messages.success(PREFIX, "Ab jetzt höchstens ", Messages.hl(max + " Matches"), " gleichzeitig (bis zum Neustart)"));
    }

    private void importLobby(CommandSender sender, MatchManager<?> manager, String[] args) {
        MatchLobbies lobbies = manager.lobbies();
        if (args.length < 2 || !args[1].equalsIgnoreCase("import")) {
            sender.sendMessage(Messages.error(PREFIX, "Benutze ", Messages.hl("/match lobby import")));
            return;
        }
        if (lobbies == null) {
            sender.sendMessage(Messages.error(PREFIX, "Dieses Spiel hat keine eigene Wartelobby pro Match"));
            return;
        }
        sender.sendMessage(Messages.info(PREFIX, "Die Wartelobby wird übernommen"));
        String worldName = lobbies.lobbyWorldName();
        org.bukkit.World world = worldName != null ? org.bukkit.Bukkit.getWorld(worldName) : null;
        if (world != null) {
            world.save(true); // flush: the import reads the region files right after
        }
        Tasks.async(() -> {
            try {
                return lobbies.importFolder();
            } catch (RuntimeException exception) {
                CrimxAPI.get().getLogger().log(java.util.logging.Level.SEVERE, "Lobby import failed", exception);
                return false;
            }
        }, success -> sender.sendMessage(success
                ? Messages.success(PREFIX, "Die Wartelobby wurde übernommen, neue Matches nutzen sie")
                : Messages.error(PREFIX, "Die Wartelobby konnte nicht übernommen werden (Spawn gesetzt, Weltordner vorhanden?)")));
    }

    private void help(CommandSender sender) {
        sender.sendMessage(Messages.info(PREFIX, "Befehle"));
        Stream.of("/match list", "/match tp <Match>", "/match max <Anzahl>", "/match drain", "/match lobby import")
                .forEach(line -> sender.sendMessage(Component.text().append(Prefix.BULLET).append(Messages.hl(line)).build()));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String @NotNull [] args) {
        MatchManager<?> manager = MatchManager.current();
        if (args.length == 1) {
            return filter(List.of("list", "tp", "max", "drain", "lobby"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("tp") && manager != null) {
            return filter(manager.matches().stream().map(GameMatch::id).toList(), args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("lobby")) {
            return filter(List.of("import"), args[1]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String typed) {
        String lower = typed.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
