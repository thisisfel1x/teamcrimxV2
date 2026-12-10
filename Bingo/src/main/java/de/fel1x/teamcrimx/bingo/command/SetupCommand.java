package de.fel1x.teamcrimx.bingo.command;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/**
 * Setup of the waiting lobby, only on a setup server ({@code setup-server: true} or started with
 * {@code /setupserver bingo}).
 * <pre>
 * /setup setlobby
 * /setup settop &lt;1-3&gt;
 * /setup lobbyimport   copies the lobby world into the database for the matches
 * </pre>
 */
public class SetupCommand implements TabExecutor {

    private static final List<String> SUB_COMMANDS = List.of("setlobby", "settop", "lobbyimport");

    private final Bingo bingo;

    public SetupCommand(Bingo bingo) {
        this.bingo = bingo;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (!this.bingo.isSetupServer()) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Die Wartelobby wird auf einem Setup-Server eingerichtet ",
                    Messages.text("(/setupserver bingo)", net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY)));
            return true;
        }
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        if (sub.equals("lobbyimport")) {
            this.importLobby(player);
            return true;
        }
        String key = switch (sub) {
            case "setlobby" -> "lobby";
            case "settop" -> args.length == 2 && List.of("1", "2", "3").contains(args[1]) ? "TOP" + args[1] : null;
            default -> null;
        };
        if (key == null) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Nutzung: /setup <setlobby|settop 1-3|lobbyimport>"));
            return true;
        }
        if (this.bingo.getWaitingLobby().saveLocation(key, player.getLocation())) {
            player.sendMessage(Messages.info(Prefix.BINGO, Messages.hl(key), " wurde gesetzt"));
        } else {
            player.sendMessage(Messages.error(Prefix.BINGO, "Die Position konnte nicht gespeichert werden"));
        }
        return true;
    }

    private void importLobby(Player player) {
        String worldName = this.bingo.getWaitingLobby().getWorldName();
        if (worldName == null) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Setze zuerst den Spawn der Wartelobby mit ", Messages.hl("/setup setlobby")));
            return;
        }
        World world = Bukkit.getWorld(worldName);
        if (world != null) {
            world.save(true); // flush: the import reads the region files right after
        }
        player.sendMessage(Messages.info(Prefix.BINGO, "Die Wartelobby ", Messages.hl(worldName), " wird übernommen"));
        Tasks.async(() -> this.bingo.getLobbies().importFolder(), imported -> player.sendMessage(imported
                ? Messages.success(Prefix.BINGO, "Die Wartelobby wurde übernommen, neue Matches nutzen sie")
                : Messages.error(Prefix.BINGO, "Die Wartelobby konnte nicht übernommen werden, siehe Konsole")));
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return SUB_COMMANDS.stream().filter(sub -> sub.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        return args.length == 2 && args[0].equalsIgnoreCase("settop") ? List.of("1", "2", "3") : List.of();
    }
}
