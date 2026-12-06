package de.fel1x.teamcrimx.forceitembattle.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.FibPlayer;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /itemrecipe} shows the crafting recipe of the item the team searches.
 */
public class RecipeCommand implements TabExecutor {

    private final ForceItemBattle plugin;

    public RecipeCommand(ForceItemBattle plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        FibPlayer fibPlayer = this.plugin.getGame().get(player);
        Material current = fibPlayer != null && !fibPlayer.isSpectator() && fibPlayer.getTeam() != null
                ? fibPlayer.getTeam().getCurrentItem() : null;
        if (this.plugin.getGamestate() != Gamestate.INGAME || current == null) {
            player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Rezepte gibt es nur während der Runde"));
            return true;
        }

        List<Recipe> recipes = Bukkit.getRecipesFor(new ItemStack(current));
        if (recipes.isEmpty()) {
            player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Für dieses Item gibt es kein Rezept"));
        } else if (!this.plugin.getInventories().openRecipe(player, current, recipes)) {
            // smelting, smithing, ...
            player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Dieses Item wird nicht an der Werkbank hergestellt"));
        }
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
