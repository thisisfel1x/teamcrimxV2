package de.fel1x.teamcrimx.forceitembattle.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.FibPlayer;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import de.fel1x.teamcrimx.forceitembattle.settings.Setting;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /backpack} opens the inventory the team shares (setting "Backpack").
 */
public class BackpackCommand implements TabExecutor {

    private final ForceItemBattle plugin;

    public BackpackCommand(ForceItemBattle plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (!this.plugin.getSettings().isEnabled(Setting.BACKPACK)) {
            player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Der Backpack ist in dieser Runde deaktiviert"));
            return true;
        }
        FibPlayer fibPlayer = this.plugin.getGame().get(player);
        if (this.plugin.getGamestate() != Gamestate.INGAME || fibPlayer == null || fibPlayer.isSpectator() || fibPlayer.getTeam() == null) {
            player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Der Backpack ist nur während der Runde verfügbar"));
            return true;
        }
        player.openInventory(fibPlayer.getTeam().getBackpack());
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
