package de.fel1x.teamcrimx.keksturm.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.arena.Variant;
import de.fel1x.teamcrimx.keksturm.game.TeamColor;
import de.fel1x.teamcrimx.keksturm.machine.MachineType;
import de.fel1x.teamcrimx.keksturm.setup.SetupManager;
import de.fel1x.teamcrimx.keksturm.setup.SetupSession;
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
 * {@code /kt setup ...}: map setup (setup server) and the waiting lobby (game servers).
 * <pre>
 * /kt setup import &lt;ordner&gt; &lt;map&gt;
 * /kt setup create &lt;map&gt; &lt;variante&gt;
 * /kt setup edit &lt;map&gt;
 * /kt setup team &lt;farbe&gt;
 * /kt setup builder &lt;name&gt;
 * /kt setup machine &lt;typ&gt;
 * /kt setup undo
 * /kt setup info
 * /kt setup save
 * /kt setup leave
 * /kt setup list
 * /kt setup lobby
 * /kt setup top &lt;1-3&gt;
 * </pre>
 */
public class KeksturmCommand implements TabExecutor {

    private static final String PERMISSION = "keksturm.setup";
    private static final List<String> MAP_COMMANDS = List.of("import", "create", "edit", "team", "builder", "machine", "undo",
            "info", "save", "leave", "list");
    private static final List<String> LOBBY_COMMANDS = List.of("lobby", "top", "lobbyimport");

    private final Keksturm plugin;

    public KeksturmCommand(Keksturm plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (args.length < 2 || !args[0].equalsIgnoreCase("setup") || !player.hasPermission(PERMISSION)) {
            player.sendMessage(Messages.info(Keksturm.PREFIX, "Sammle Cookies, baue Maschinen und fülle euren Turm als Erstes"));
            return true;
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        String[] rest = Arrays.copyOfRange(args, 2, args.length);

        if (LOBBY_COMMANDS.contains(sub)) {
            this.lobby(player, sub, rest);
            return true;
        }
        SetupManager manager = this.plugin.getSetupManager();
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
                    player.sendMessage(Messages.error(prefix, "Nutzung: /kt setup import <ordner> <map>"));
                    return;
                }
                manager.importWorld(player, args[0], args[1]);
            }
            case "create" -> {
                Variant variant = args.length == 2 ? Variant.byName(args[1]) : null;
                if (variant == null) {
                    player.sendMessage(Messages.error(prefix, "Nutzung: /kt setup create <map> <" + variants() + ">"));
                    return;
                }
                manager.create(player, args[0], variant);
            }
            case "edit" -> {
                if (args.length != 1) {
                    player.sendMessage(Messages.error(prefix, "Nutzung: /kt setup edit <map>"));
                    return;
                }
                manager.edit(player, args[0]);
            }
            case "machine" -> {
                MachineType type = args.length == 1 ? MachineType.byName(args[0]) : null;
                if (type == null) {
                    player.sendMessage(Messages.error(prefix, "Nutzung: /kt setup machine <typ>"));
                    return;
                }
                manager.saveMachine(player, type);
            }
            case "list" -> Tasks.async(() -> this.plugin.getArenas().listNames(), names ->
                    player.sendMessage(Messages.info(prefix, "Maps: ", Messages.hl(names.isEmpty() ? "keine" : String.join(", ", names)))));
            case "save" -> manager.save(player);
            case "leave" -> manager.leave(player);
            default -> {
                SetupSession session = manager.getSession(player);
                if (session == null) {
                    player.sendMessage(Messages.error(prefix, "Starte zuerst ein Setup mit /kt setup create oder edit"));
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
                TeamColor color = args.length == 1 ? TeamColor.byName(args[0]) : null;
                if (color == null || !session.getArena().getTeams().containsKey(color)) {
                    player.sendMessage(Messages.error(prefix, "Nutzung: /kt setup team <farbe>"));
                    return;
                }
                session.setTeam(color);
                manager.sendTeam(player, session);
            }
            case "builder" -> {
                if (args.length == 0) {
                    player.sendMessage(Messages.error(prefix, "Nutzung: /kt setup builder <name>"));
                    return;
                }
                String old = session.getArena().getBuilder();
                session.getArena().setBuilder(String.join(" ", args));
                session.record("Erbauer", () -> session.getArena().setBuilder(old));
                player.sendMessage(Messages.success(prefix, "Der Erbauer wurde gesetzt"));
            }
            case "undo" -> {
                SetupSession.Change change = session.undo();
                if (change == null) {
                    player.sendMessage(Messages.error(prefix, "Es gibt nichts rückgängig zu machen"));
                } else {
                    player.sendMessage(Messages.info(prefix, Messages.hl(change.description()), " wurde rückgängig gemacht"));
                }
            }
            case "info" -> manager.sendMissing(player, session);
            default -> player.sendMessage(Messages.error(prefix, "Unbekannter Befehl, siehe Tab-Vervollständigung"));
        }
    }

    private void lobby(Player player, String sub, String[] args) {
        if (sub.equals("lobbyimport")) {
            this.importLobby(player);
            return;
        }
        String worldName = player.getWorld().getName();
        if (!this.plugin.isSetupServer()) {
            // in a match the player stands in a copy of the lobby world
            KtMatch match = this.plugin.getMatch(player);
            if (match == null || !match.getGamestate().isLobbyPhase() || this.plugin.getWaitingLobby().getWorldName() == null) {
                player.sendMessage(Messages.error(Keksturm.PREFIX, "Die Wartelobby kann nur vor der Runde in der Wartelobby eingerichtet werden"));
                return;
            }
            worldName = this.plugin.getWaitingLobby().getWorldName();
        }
        String key = sub.equals("lobby") ? "lobby" : args.length == 1 && List.of("1", "2", "3").contains(args[0]) ? "TOP" + args[0] : null;
        if (key == null) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Nutzung: /kt setup <lobby|top 1-3>"));
            return;
        }
        if (this.plugin.getWaitingLobby().saveLocation(key, player.getLocation(), worldName)) {
            player.sendMessage(Messages.info(Keksturm.PREFIX, Messages.hl(key), " wurde gesetzt, wirksam für neue Matches nach einem Neustart"));
        } else {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Die Position konnte nicht gespeichert werden"));
        }
    }

    /**
     * Saves the lobby world (if loaded) and stores it in the database for the waiting lobbies of the
     * matches. Done on the setup server after building or moving the lobby.
     */
    private void importLobby(Player player) {
        String worldName = this.plugin.getWaitingLobby().getWorldName();
        if (worldName == null) {
            player.sendMessage(Messages.error(Keksturm.PREFIX, "Setze zuerst den Spawn der Wartelobby mit ", Messages.hl("/kt setup lobby")));
            return;
        }
        org.bukkit.World world = org.bukkit.Bukkit.getWorld(worldName);
        if (world != null) {
            world.save(true); // flush: the import reads the region files right after
        }
        player.sendMessage(Messages.info(Keksturm.PREFIX, "Die Wartelobby ", Messages.hl(worldName), " wird übernommen"));
        Tasks.async(() -> this.plugin.getLobbies().importFolder(), imported -> player.sendMessage(imported
                ? Messages.success(Keksturm.PREFIX, "Die Wartelobby wurde übernommen, neue Matches nutzen sie")
                : Messages.error(Keksturm.PREFIX, "Die Wartelobby konnte nicht übernommen werden")));
    }

    private static String variants() {
        return String.join("|", Arrays.stream(Variant.values()).map(Variant::getName).toList());
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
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
                case "team" -> filter(Arrays.stream(TeamColor.values()).map(color -> color.name().toLowerCase(Locale.ROOT)), args[2]);
                case "machine" -> filter(Arrays.stream(MachineType.values()).map(type -> type.name().toLowerCase(Locale.ROOT)), args[2]);
                case "top" -> List.of("1", "2", "3");
                default -> List.of();
            };
        }
        if (args.length == 4 && sub.equals("create")) {
            return filter(Arrays.stream(Variant.values()).map(Variant::getName), args[3]);
        }
        return List.of();
    }

    private static List<String> filter(Stream<String> values, String input) {
        return values.filter(value -> value.startsWith(input.toLowerCase(Locale.ROOT))).toList();
    }
}
