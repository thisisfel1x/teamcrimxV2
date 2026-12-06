package de.fel1x.teamcrimx.forceitembattle.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /top} teleports a player of the round onto the highest block above them (not in the Nether, which has
 * a bedrock roof).
 */
public class TopCommand implements TabExecutor {

    private final ForceItemBattle plugin;

    public TopCommand(ForceItemBattle plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (this.plugin.getGamestate() != Gamestate.INGAME || !this.plugin.getGame().isPlaying(player)) {
            player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Das geht nur während der Runde"));
            return true;
        }
        if (player.getWorld().getEnvironment() == World.Environment.NETHER) {
            player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Im Nether ist das nicht möglich"));
            return true;
        }
        this.plugin.teleport(player, player.getWorld().getHighestBlockAt(player.getLocation()).getLocation()
                .add(0.5, 1, 0.5).setDirection(player.getLocation().getDirection()));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
