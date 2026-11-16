package de.fel1x.teamcrimx.crimxpaper.command;

import de.fel1x.teamcrimx.crimxapi.cosmetic.CosmeticCategory;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.CosmeticRegistry;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.WinAnimationCosmetic;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/**
 * {@code /cosmeticdebug <win animation>} - previews a win animation.
 */
public class CosmeticDebugCommand implements TabExecutor {

    private final CrimxPaper plugin;

    public CosmeticDebugCommand(CrimxPaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }

        CosmeticRegistry cosmetic = args.length == 1 ? CosmeticRegistry.byId(args[0].toUpperCase(Locale.ROOT)) : null;
        if (cosmetic == null || !(cosmetic.create(player) instanceof WinAnimationCosmetic animation)) {
            player.sendMessage(Messages.info(Prefix.GADGETS, "Siegesanimationen: ",
                    Messages.hl(String.join(", ", this.animations()))));
            return true;
        }

        animation.win();
        return true;
    }

    private List<String> animations() {
        return CosmeticRegistry.filterByCategory(CosmeticCategory.WIN_ANIMATION).stream().map(Enum::name).toList();
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return args.length == 1 ? CommandUtil.complete(args[0].toLowerCase(Locale.ROOT),
                this.animations().stream().map(name -> name.toLowerCase(Locale.ROOT)).toArray(String[]::new)) : List.of();
    }
}
