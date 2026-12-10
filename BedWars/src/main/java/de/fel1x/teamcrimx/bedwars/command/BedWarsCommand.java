package de.fel1x.teamcrimx.bedwars.command;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.bedwars.arena.SpawnerData;
import de.fel1x.teamcrimx.bedwars.game.GameMode;
import de.fel1x.teamcrimx.bedwars.game.TeamColor;
import de.fel1x.teamcrimx.bedwars.setup.SetupManager;
import de.fel1x.teamcrimx.bedwars.setup.SetupSession;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * {@code /bw setup ...}: map setup (setup server) and the waiting lobby (game servers).
 * <pre>
 * /bw setup import &lt;ordner&gt; &lt;map&gt;
 * /bw setup create &lt;map&gt; &lt;modus&gt;
 * /bw setup edit &lt;map&gt;
 * /bw setup team &lt;farbe|global&gt;
 * /bw setup spec
 * /bw setup builder &lt;name&gt;
 * /bw setup undo
 * /bw setup info
 * /bw setup save
 * /bw setup leave
 * /bw setup list
 * /bw setup lobby
 * /bw setup top &lt;1-3&gt;
 * </pre>
 */
public class BedWarsCommand implements TabExecutor {

    private static final List<String> MAP_COMMANDS = List.of("import", "create", "edit", "team", "spec", "builder", "undo",
            "info", "save", "leave", "list");
    private static final List<String> LOBBY_COMMANDS = List.of("lobby", "top", "lobbyimport");

    private final BedWars bedWars;

    public BedWarsCommand(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (args.length < 2 || !args[0].equalsIgnoreCase("setup") || !player.hasPermission("bedwars.setup")) {
            player.sendMessage(Messages.info(BedWars.PREFIX, "Klassisches BedWars mit Bronze, Eisen und Gold"));
            return true;
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        String[] rest = Arrays.copyOfRange(args, 2, args.length);

        if (LOBBY_COMMANDS.contains(sub)) {
            this.lobby(player, sub, rest);
            return true;
        }
        SetupManager manager = this.bedWars.getSetupManager();
        if (manager == null) {
            player.sendMessage(Messages.error(SetupManager.prefix(), "Maps werden nur auf dem Setup-Server eingerichtet (setup-server: true)"));
            return true;
        }
        this.map(player, manager, sub, rest);
        return true;
    }

    private void map(Player player, SetupManager manager, String sub, String[] args) {
        Component prefix = SetupManager.prefix();
        switch (sub) {
            case "import" -> {
                if (args.length != 2) {
                    player.sendMessage(Messages.error(prefix, "Nutzung: /bw setup import <ordner> <map>"));
                    return;
                }
                manager.importWorld(player, args[0], args[1]);
            }
            case "create" -> {
                GameMode mode = args.length == 2 ? GameMode.byName(args[1]) : null;
                if (mode == null) {
                    player.sendMessage(Messages.error(prefix, "Nutzung: /bw setup create <map> <" + modes() + ">"));
                    return;
                }
                manager.create(player, args[0], mode);
            }
            case "edit" -> {
                if (args.length != 1) {
                    player.sendMessage(Messages.error(prefix, "Nutzung: /bw setup edit <map>"));
                    return;
                }
                manager.edit(player, args[0]);
            }
            case "list" -> Tasks.async(() -> this.bedWars.getArenas().listNames(), names -> {
                player.sendMessage(Messages.info(prefix, "Maps: ", Messages.hl(names.isEmpty() ? "keine" : String.join(", ", names))));
            });
            case "save" -> manager.save(player);
            case "leave" -> manager.leave(player);
            default -> {
                SetupSession session = manager.getSession(player);
                if (session == null) {
                    player.sendMessage(Messages.error(prefix, "Starte zuerst ein Setup mit /bw setup create oder edit"));
                    return;
                }
                this.session(player, manager, session, sub, args);
            }
        }
    }

    private void session(Player player, SetupManager manager, SetupSession session, String sub, String[] args) {
        Component prefix = SetupManager.prefix();
        switch (sub) {
            case "team" -> {
                if (args.length == 1 && args[0].equalsIgnoreCase("global")) {
                    session.setTeam(null);
                } else {
                    TeamColor color = args.length == 1 ? TeamColor.byName(args[0]) : null;
                    if (color == null || !session.getArena().getTeams().containsKey(color)) {
                        player.sendMessage(Messages.error(prefix, "Nutzung: /bw setup team <farbe|global>"));
                        return;
                    }
                    session.setTeam(color);
                }
                manager.sendTeam(player, session);
            }
            case "spec" -> {
                session.getArena().setSpectator(Position.of(player.getLocation()));
                player.sendMessage(Messages.success(prefix, "Der Spectator-Spawn wurde gesetzt"));
            }
            case "builder" -> {
                if (args.length == 0) {
                    player.sendMessage(Messages.error(prefix, "Nutzung: /bw setup builder <name>"));
                    return;
                }
                session.getArena().setBuilder(String.join(" ", args));
                player.sendMessage(Messages.success(prefix, "Der Erbauer wurde gesetzt"));
            }
            case "undo" -> {
                SpawnerData removed = session.undo();
                if (removed == null) {
                    player.sendMessage(Messages.error(prefix, "Es gibt nichts rückgängig zu machen"));
                } else {
                    player.sendMessage(Messages.info(prefix, "Der letzte ", Messages.hl(removed.type().getDisplayName() + "-Spawner"), " wurde entfernt"));
                }
            }
            case "info" -> manager.sendMissing(player, session.getArena());
            default -> player.sendMessage(Messages.error(prefix, "Unbekannter Befehl, siehe Tab-Vervollständigung"));
        }
    }

    private void lobby(Player player, String sub, String[] args) {
        if (sub.equals("lobbyimport")) {
            this.importLobby(player);
            return;
        }
        BedWarsMatch match = this.bedWars.getMatch(player);
        String worldName = player.getWorld().getName();
        if (!this.bedWars.isSetupServer()) {
            // in a match the player stands in a copy of the lobby world
            if (match == null || !match.getGamestate().isLobbyPhase() || this.bedWars.getWaitingLobby().getWorldName() == null) {
                player.sendMessage(Messages.error(BedWars.PREFIX, "Die Wartelobby kann nur vor der Runde in der Wartelobby eingerichtet werden"));
                return;
            }
            worldName = this.bedWars.getWaitingLobby().getWorldName();
        }
        String key = sub.equals("lobby") ? "lobby" : args.length == 1 && List.of("1", "2", "3").contains(args[0]) ? "TOP" + args[0] : null;
        if (key == null) {
            player.sendMessage(Messages.error(BedWars.PREFIX, "Nutzung: /bw setup <lobby|top 1-3>"));
            return;
        }
        if (this.bedWars.getWaitingLobby().saveLocation(key, player.getLocation(), worldName)) {
            player.sendMessage(Messages.info(BedWars.PREFIX, Messages.hl(key), " wurde gesetzt, wirksam für neue Matches nach einem Neustart"));
        } else {
            player.sendMessage(Messages.error(BedWars.PREFIX, "Die Position konnte nicht gespeichert werden"));
        }
    }

    /**
     * Saves the lobby world (if loaded) and stores it in the database for the waiting lobbies of the
     * matches. Done on the setup server after building or moving the lobby.
     */
    private void importLobby(Player player) {
        String worldName = this.bedWars.getWaitingLobby().getWorldName();
        if (worldName == null) {
            player.sendMessage(Messages.error(BedWars.PREFIX, "Setze zuerst den Spawn der Wartelobby mit ", Messages.hl("/bw setup lobby")));
            return;
        }
        org.bukkit.World world = org.bukkit.Bukkit.getWorld(worldName);
        if (world != null) {
            world.save(true); // flush: the import reads the region files right after
        }
        player.sendMessage(Messages.info(BedWars.PREFIX, "Die Wartelobby ", Messages.hl(worldName), " wird übernommen"));
        Tasks.async(() -> this.bedWars.getLobbies().importFolder(), imported -> player.sendMessage(imported
                ? Messages.success(BedWars.PREFIX, "Die Wartelobby wurde übernommen, neue Matches nutzen sie")
                : Messages.error(BedWars.PREFIX, "Die Wartelobby konnte nicht übernommen werden")));
    }

    private static String modes() {
        return String.join("|", Arrays.stream(GameMode.values()).map(GameMode::getName).toList());
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("bedwars.setup")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(Stream.of("setup"), args[0]);
        }
        if (args.length == 2) {
            return filter(Stream.concat(MAP_COMMANDS.stream(), LOBBY_COMMANDS.stream()), args[1]);
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        if (args.length == 3) {
            return switch (sub) {
                case "team" -> filter(Stream.concat(Arrays.stream(TeamColor.values()).map(color -> color.name().toLowerCase(Locale.ROOT)),
                        Stream.of("global")), args[2]);
                case "top" -> List.of("1", "2", "3");
                default -> List.of();
            };
        }
        if (args.length == 4 && sub.equals("create")) {
            return filter(Arrays.stream(GameMode.values()).map(GameMode::getName), args[3]);
        }
        return List.of();
    }

    private static List<String> filter(Stream<String> values, String input) {
        return values.filter(value -> value.startsWith(input.toLowerCase(Locale.ROOT))).toList();
    }
}
