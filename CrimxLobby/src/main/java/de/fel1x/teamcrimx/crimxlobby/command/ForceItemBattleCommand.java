package de.fel1x.teamcrimx.crimxlobby.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.OptionalInt;
import java.util.stream.IntStream;

/**
 * {@code /forceitembattle <teams> <players per team>} - starts (or joins) a ForceItemBattle server of any size,
 * besides the sizes of the NPC. Goes through the quick join, so a joinable server of that size is preferred.
 */
public class ForceItemBattleCommand implements TabExecutor {

    // the limits of ForceItemBattle (GameSize): 18 team colors, 16 players per team
    private static final int MAX_TEAMS = 18;
    private static final int MAX_TEAM_SIZE = 16;

    private final CrimxLobby plugin;

    public ForceItemBattleCommand(CrimxLobby plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        OptionalInt teams = args.length == 2 ? parse(args[0], MAX_TEAMS) : OptionalInt.empty();
        OptionalInt teamSize = args.length == 2 ? parse(args[1], MAX_TEAM_SIZE) : OptionalInt.empty();
        if (teams.isEmpty() || teamSize.isEmpty()) {
            player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Nutzung: /" + label + " <Teams 1-" + MAX_TEAMS
                    + "> <Spieler pro Team 1-" + MAX_TEAM_SIZE + ">"));
            return true;
        }

        String size = teams.getAsInt() + "x" + teamSize.getAsInt();
        player.sendMessage(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Suche einen Server mit der Größe ", Messages.hl(size)));
        this.plugin.getQuickJoin().request(player, this.plugin.getGameVariants().forceItemBattle(size));
        return true;
    }

    private static OptionalInt parse(String text, int max) {
        try {
            int value = Integer.parseInt(text);
            return value >= 1 && value <= max ? OptionalInt.of(value) : OptionalInt.empty();
        } catch (NumberFormatException exception) {
            return OptionalInt.empty();
        }
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        int max = switch (args.length) {
            case 1 -> MAX_TEAMS;
            case 2 -> MAX_TEAM_SIZE;
            default -> 0;
        };
        String typed = args.length > 0 ? args[args.length - 1] : "";
        return IntStream.rangeClosed(1, max).mapToObj(String::valueOf).filter(value -> value.startsWith(typed)).toList();
    }
}
