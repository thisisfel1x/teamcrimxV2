package de.fel1x.teamcrimx.bingo.command;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /items} shows the card of the match as inventory.
 */
public class ItemsCommand implements TabExecutor {

    private final Bingo bingo;

    public ItemsCommand(Bingo bingo) {
        this.bingo = bingo;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        BingoMatch match = this.bingo.getMatch(player);
        if (match == null || !match.contains(player)) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Du bist in keiner Runde"));
            return true;
        }
        match.getInventories().openItems(player);
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
