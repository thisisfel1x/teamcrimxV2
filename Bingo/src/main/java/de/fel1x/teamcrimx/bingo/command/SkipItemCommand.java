package de.fel1x.teamcrimx.bingo.command;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.BingoMatch;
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
 * {@code /skipitem} replaces items of the card while the players wait on their spawns.
 */
public class SkipItemCommand implements TabExecutor {

    private final Bingo bingo;

    public SkipItemCommand(Bingo bingo) {
        this.bingo = bingo;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        BingoMatch match = this.bingo.getMatch(player);
        if (match == null || match.getGamestate() != Gamestate.PREGAME) {
            player.sendMessage(Messages.error(Prefix.BINGO, "Items können nur kurz vor dem Start ausgetauscht werden"));
            return true;
        }
        match.getInventories().openSkip(player);
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
