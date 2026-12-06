package de.fel1x.teamcrimx.crimxutils.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxutils.CrimxUtils;
import de.fel1x.teamcrimx.crimxutils.world.WorldEntry;
import de.fel1x.teamcrimx.crimxutils.world.WorldPreset;
import de.fel1x.teamcrimx.crimxutils.world.WorldRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * {@code /world}: list, create, load, unload and visit worlds.
 */
public class WorldCommand implements TabExecutor {

    private static final List<String> SUBCOMMANDS = List.of("list", "tp", "create", "load", "unload", "info",
            "setspawn", "spawn", "autoload", "remove");

    private final CrimxUtils plugin;
    private final WorldRegistry registry;

    public WorldCommand(CrimxUtils plugin) {
        this.plugin = plugin;
        this.registry = plugin.getRegistry();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        try {
            switch (sub) {
                case "list" -> this.list(sender);
                case "tp" -> this.teleport(sender, args);
                case "create" -> this.create(sender, args);
                case "load" -> this.load(sender, args);
                case "unload" -> this.unload(sender, args);
                case "info" -> this.info(sender, args);
                case "setspawn" -> this.setSpawn(sender);
                case "spawn" -> this.spawn(sender);
                case "autoload" -> this.autoload(sender, args);
                case "remove" -> this.remove(sender, args);
                default -> this.help(sender, label);
            }
        } catch (RuntimeException exception) {
            this.plugin.getLogger().log(Level.SEVERE, "/world " + String.join(" ", args) + " failed", exception);
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Das hat nicht geklappt: ", Messages.text(String.valueOf(exception.getMessage()), NamedTextColor.RED)));
        }
        return true;
    }

    private void help(CommandSender sender, String label) {
        sender.sendMessage(Messages.info(CrimxUtils.PREFIX, "Befehle:"));
        String[][] lines = {
                {"list", "alle Welten, ein Klick teleportiert"},
                {"tp <welt> [spieler]", "zum Spawn einer Welt"},
                {"create <name> [typ] [seed]", "Typen: " + presets()},
                {"load <ordner> [typ]", "lädt eine Welt, unbekannte Ordner werden übernommen"},
                {"unload <welt> [nosave]", "entlädt eine Welt"},
                {"info [welt]", "Typ, Seed, Spieler, Chunks"},
                {"setspawn", "setzt den Spawn der Welt"},
                {"spawn", "zum Spawn der aktuellen Welt"},
                {"autoload <welt> <an|aus>", "beim Serverstart laden"},
                {"remove <welt>", "vergisst die Welt, der Ordner bleibt"}};
        for (String[] line : lines) {
            sender.sendMessage(Component.text().append(Prefix.BULLET)
                    .append(Messages.join(NamedTextColor.GRAY, Messages.hl("/" + label + " " + line[0]), Prefix.SEPARATOR, line[1])).build());
        }
    }

    // ---------------------------------------------------------------- list / info

    private void list(CommandSender sender) {
        sender.sendMessage(Messages.info(CrimxUtils.PREFIX, "Welten auf diesem Server:"));
        Set<String> shown = new LinkedHashSet<>();
        for (World world : Bukkit.getWorlds()) {
            shown.add(world.getName());
            WorldEntry entry = this.registry.get(world.getName());
            Component state = this.registry.isMainWorld(world) ? Messages.text("Hauptwelt", NamedTextColor.AQUA)
                    : Messages.text("geladen", NamedTextColor.GREEN);
            sender.sendMessage(this.entryLine(world.getName(), state,
                    Messages.join(NamedTextColor.GRAY, world.getPlayers().size() + " Spieler",
                            entry != null ? ", " + entry.preset().id() + (entry.autoload() ? ", autoload" : "") : "")));
        }
        for (WorldEntry entry : this.registry.getEntries()) {
            if (shown.add(entry.name())) {
                sender.sendMessage(this.entryLine(entry.name(), Messages.text("entladen", NamedTextColor.GRAY),
                        Messages.join(NamedTextColor.GRAY, entry.preset().id() + (entry.autoload() ? ", autoload" : ""))));
            }
        }
        for (String folder : this.registry.findUnregisteredFolders()) {
            if (shown.add(folder)) {
                sender.sendMessage(this.entryLine(folder, Messages.text("nicht übernommen", NamedTextColor.DARK_GRAY),
                        Messages.join(NamedTextColor.GRAY, "/world load " + folder)));
            }
        }
    }

    // a click teleports into the world (and loads it if necessary)
    private Component entryLine(String name, Component state, Component details) {
        return Component.text().append(Prefix.BULLET)
                .append(Component.text(name, NamedTextColor.YELLOW)
                        .clickEvent(ClickEvent.runCommand("/world tp " + name))
                        .hoverEvent(HoverEvent.showText(Messages.join(NamedTextColor.GRAY, "Klicke zum ", Messages.text("Teleportieren", NamedTextColor.GREEN)))))
                .append(Prefix.SEPARATOR).append(state)
                .append(Prefix.SEPARATOR).append(details).build();
    }

    private void info(CommandSender sender, String[] args) {
        World world = args.length > 1 ? Bukkit.getWorld(args[1]) : sender instanceof Player player ? player.getWorld() : null;
        if (world == null) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, args.length > 1 ? "Diese Welt ist nicht geladen" : "Gib eine Welt an"));
            return;
        }
        WorldEntry entry = this.registry.get(world.getName());
        Location spawn = world.getSpawnLocation();
        sender.sendMessage(Messages.info(CrimxUtils.PREFIX, "Welt ", Messages.hl(world.getName())));
        this.detail(sender, "Typ", entry != null ? entry.preset().id() : this.registry.isMainWorld(world) ? "Hauptwelt" : "nicht übernommen");
        this.detail(sender, "Umgebung", world.getEnvironment().name().toLowerCase(Locale.ROOT));
        this.detail(sender, "Seed", String.valueOf(world.getSeed()));
        this.detail(sender, "Spieler", String.valueOf(world.getPlayers().size()));
        this.detail(sender, "Geladene Chunks", String.valueOf(world.getLoadedChunks().length));
        this.detail(sender, "Entities", String.valueOf(world.getEntityCount()));
        this.detail(sender, "Spawn", spawn.getBlockX() + " " + spawn.getBlockY() + " " + spawn.getBlockZ());
        this.detail(sender, "Autoload", entry == null ? "-" : entry.autoload() ? "an" : "aus");
    }

    private void detail(CommandSender sender, String key, String value) {
        sender.sendMessage(Component.text().append(Prefix.BULLET)
                .append(Messages.join(NamedTextColor.GRAY, key, Prefix.SEPARATOR, Messages.hl(value))).build());
    }

    // ---------------------------------------------------------------- travel

    private void teleport(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Nutzung: /world tp <welt> [spieler]"));
            return;
        }
        Player target = args.length > 2 ? Bukkit.getPlayerExact(args[2]) : sender instanceof Player player ? player : null;
        if (target == null) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, args.length > 2 ? "Dieser Spieler ist nicht online" : "Gib einen Spieler an"));
            return;
        }
        World world = Bukkit.getWorld(args[1]);
        if (world == null) {
            WorldEntry entry = this.registry.get(args[1]);
            if (entry == null) {
                sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Diese Welt kennt der Server nicht. Lade sie mit ", Messages.hl("/world load " + args[1])));
                return;
            }
            sender.sendMessage(Messages.info(CrimxUtils.PREFIX, "Die Welt ", Messages.hl(entry.name()), " wird geladen"));
            world = this.registry.load(entry.name(), entry.preset());
        }
        String name = world.getName();
        target.teleportAsync(world.getSpawnLocation()).thenAccept(success -> {
            if (success) {
                target.sendMessage(Messages.info(CrimxUtils.PREFIX, "Du bist jetzt in der Welt ", Messages.hl(name)));
            }
        });
        if (target != sender) {
            sender.sendMessage(Messages.info(CrimxUtils.PREFIX, Messages.hl(target.getName()), " wird in die Welt ", Messages.hl(name), " teleportiert"));
        }
    }

    private void spawn(CommandSender sender) {
        if (sender instanceof Player player) {
            player.teleportAsync(player.getWorld().getSpawnLocation());
        }
    }

    private void setSpawn(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            return;
        }
        Location location = player.getLocation();
        player.getWorld().setSpawnLocation(location);
        player.sendMessage(Messages.success(CrimxUtils.PREFIX, "Der Spawn der Welt ", Messages.hl(player.getWorld().getName()), " wurde gesetzt"));
    }

    // ---------------------------------------------------------------- manage

    private void create(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Nutzung: /world create <name> [" + presets() + "] [seed]"));
            return;
        }
        String name = args[1];
        if (!WorldRegistry.isValidNewName(name)) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Erlaubt sind Kleinbuchstaben, Ziffern, _ und - (höchstens 48 Zeichen)"));
            return;
        }
        if (Bukkit.getWorld(name) != null || this.registry.get(name) != null || this.registry.hasFolder(name)) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Eine Welt mit diesem Namen gibt es schon"));
            return;
        }
        WorldPreset preset = args.length > 2 ? WorldPreset.byId(args[2]) : WorldPreset.NORMAL;
        if (preset == null) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Unbekannter Typ. Möglich: ", Messages.hl(presets())));
            return;
        }
        Long seed = null;
        if (args.length > 3) {
            try {
                seed = Long.parseLong(args[3]);
            } catch (NumberFormatException exception) {
                seed = (long) args[3].hashCode(); // like vanilla: text seeds are hashed
            }
        }
        sender.sendMessage(Messages.info(CrimxUtils.PREFIX, "Die Welt ", Messages.hl(name), " wird erstellt"));
        World world = this.registry.create(name, preset, seed);
        sender.sendMessage(Messages.success(CrimxUtils.PREFIX, "Die Welt ", Messages.hl(world.getName()), " wurde erstellt"));
        if (sender instanceof Player player) {
            player.teleportAsync(world.getSpawnLocation());
        }
    }

    private void load(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Nutzung: /world load <ordner> [" + presets() + "]"));
            return;
        }
        String name = args[1];
        if (Bukkit.getWorld(name) != null) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Diese Welt ist bereits geladen"));
            return;
        }
        WorldEntry entry = this.registry.get(name);
        if (entry == null && (!WorldRegistry.isValidFolderName(name) || !this.registry.hasFolder(name))) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Es gibt keinen Weltordner ", Messages.hl(name)));
            return;
        }
        WorldPreset preset = entry != null ? entry.preset() : args.length > 2 ? WorldPreset.byId(args[2]) : WorldPreset.NORMAL;
        if (preset == null) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Unbekannter Typ. Möglich: ", Messages.hl(presets())));
            return;
        }
        World world = this.registry.load(entry != null ? entry.name() : name, preset);
        sender.sendMessage(Messages.success(CrimxUtils.PREFIX, "Die Welt ", Messages.hl(world.getName()), " wurde geladen"));
    }

    private void unload(CommandSender sender, String[] args) {
        World world = args.length > 1 ? Bukkit.getWorld(args[1]) : null;
        if (world == null) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Diese Welt ist nicht geladen"));
            return;
        }
        if (this.registry.isMainWorld(world)) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Die Hauptwelt kann nicht entladen werden"));
            return;
        }
        boolean save = args.length < 3 || !args[2].equalsIgnoreCase("nosave");
        String name = world.getName();
        if (this.registry.unload(world, save)) {
            sender.sendMessage(Messages.success(CrimxUtils.PREFIX, "Die Welt ", Messages.hl(name), " wurde entladen", save ? "" : " (ohne Speichern)"));
        } else {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Die Welt ", Messages.hl(name), " konnte nicht entladen werden"));
        }
    }

    private void autoload(CommandSender sender, String[] args) {
        WorldEntry entry = args.length > 2 ? this.registry.get(args[1]) : null;
        if (entry == null || !(args[2].equalsIgnoreCase("an") || args[2].equalsIgnoreCase("aus"))) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Nutzung: /world autoload <welt> <an|aus> (nur übernommene Welten)"));
            return;
        }
        boolean enabled = args[2].equalsIgnoreCase("an");
        this.registry.setAutoload(entry, enabled);
        sender.sendMessage(Messages.success(CrimxUtils.PREFIX, "Die Welt ", Messages.hl(entry.name()),
                enabled ? " wird beim Start geladen" : " wird beim Start nicht mehr geladen"));
    }

    private void remove(CommandSender sender, String[] args) {
        WorldEntry entry = args.length > 1 ? this.registry.get(args[1]) : null;
        if (entry == null) {
            sender.sendMessage(Messages.error(CrimxUtils.PREFIX, "Diese Welt ist nicht übernommen"));
            return;
        }
        this.registry.remove(entry);
        sender.sendMessage(Messages.success(CrimxUtils.PREFIX, "Die Welt ", Messages.hl(entry.name()),
                " wurde vergessen. Ihr Ordner bleibt erhalten"));
    }

    private static String presets() {
        return String.join("|", Arrays.stream(WorldPreset.values()).map(WorldPreset::id).toList());
    }

    // ---------------------------------------------------------------- tab completion

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return filter(SUBCOMMANDS.stream(), args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return switch (sub) {
                case "tp", "info" -> filter(this.allWorldNames().stream(), args[1]);
                case "unload" -> filter(Bukkit.getWorlds().stream().filter(world -> !this.registry.isMainWorld(world)).map(World::getName), args[1]);
                case "load" -> filter(Stream.concat(this.registry.getEntries().stream().map(WorldEntry::name)
                        .filter(name -> Bukkit.getWorld(name) == null), this.registry.findUnregisteredFolders().stream()), args[1]);
                case "autoload", "remove" -> filter(this.registry.getEntries().stream().map(WorldEntry::name), args[1]);
                default -> List.of();
            };
        }
        if (args.length == 3) {
            return switch (sub) {
                case "create", "load" -> filter(Arrays.stream(WorldPreset.values()).map(WorldPreset::id), args[2]);
                case "tp" -> filter(Bukkit.getOnlinePlayers().stream().map(Player::getName), args[2]);
                case "unload" -> filter(Stream.of("nosave"), args[2]);
                case "autoload" -> filter(Stream.of("an", "aus"), args[2]);
                default -> List.of();
            };
        }
        return List.of();
    }

    private List<String> allWorldNames() {
        Set<String> names = new LinkedHashSet<>();
        Bukkit.getWorlds().forEach(world -> names.add(world.getName()));
        this.registry.getEntries().forEach(entry -> names.add(entry.name()));
        return new ArrayList<>(names);
    }

    private static List<String> filter(Stream<String> values, @Nullable String typed) {
        String lower = typed == null ? "" : typed.toLowerCase(Locale.ROOT);
        return values.filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
