package de.fel1x.teamcrimx.bingo.command;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.game.BingoPlayer;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /backpack} opens the inventory the team shares.
 */
public class BackpackCommand implements TabExecutor {

    private final Bingo bingo;

    public BackpackCommand(Bingo bingo) {
        this.bingo = bingo;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        BingoMatch match = this.bingo.getMatch(player);
        BingoPlayer bingoPlayer = match != null ? match.getPlayer(player) : null;
        if (match == null || match.getGamestate() != Gamestate.INGAME || bingoPlayer == null || bingoPlayer.getTeam() == null
                || !match.getGame().isPlaying(player)) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Der Rucksack ist nur während der Runde verfügbar"));
            return true;
        }
        player.openInventory(bingoPlayer.getTeam().getBackpack());
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
