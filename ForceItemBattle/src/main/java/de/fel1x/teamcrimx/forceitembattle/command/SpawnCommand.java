package de.fel1x.teamcrimx.forceitembattle.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /spawn} teleports a player of the round back to the spawn of the game world, also from the Nether or
 * the End.
 */
public class SpawnCommand implements TabExecutor {

    private final ForceItemBattle plugin;

    public SpawnCommand(ForceItemBattle plugin) {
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
        this.plugin.teleport(player, this.plugin.getGameSpawn());
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
