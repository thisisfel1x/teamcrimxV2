package de.fel1x.teamcrimx.bingo.command;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.game.BingoPlayer;
import de.fel1x.teamcrimx.bingo.stats.Stats;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * {@code /stats [player]}
 */
public class StatsCommand implements CommandExecutor {

    private final Bingo bingo;

    public StatsCommand(Bingo bingo) {
        this.bingo = bingo;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            BingoPlayer bingoPlayer = sender instanceof Player player ? this.bingo.getPlayer(player) : null;
            if (bingoPlayer == null || !bingoPlayer.isLoaded()) {
                sender.sendMessage(Messages.error(Prefix.BINGO, "Deine Statistiken werden noch geladen"));
            } else {
                this.send(sender, sender.getName(), bingoPlayer.getStats());
            }
            return true;
        }

        String name = args[0];
        Tasks.async(() -> {
            UUID uniqueId = CrimxAPI.get().network().getUniqueId(name);
            Stats stats = uniqueId != null ? this.bingo.getStatsService().getStats(uniqueId) : null;
            if (stats == null) {
                sender.sendMessage(Messages.error(Prefix.BINGO, "Dieser Spieler hat noch nie Bingo gespielt"));
            } else {
                this.send(sender, name, stats);
            }
        });
        return true;
    }

    private void send(CommandSender sender, String name, Stats stats) {
        Component line = Component.text("--------", NamedTextColor.GRAY, TextDecoration.STRIKETHROUGH);
        Component header = Component.text().append(line)
                .append(Messages.join(NamedTextColor.GRAY, " ", Messages.hl("Statistiken"), " von ", Messages.hl(name), " "))
                .append(line).build();

        sender.sendMessage(header);
        sender.sendMessage(entry("Position im Ranking", stats.placement() > 0 ? "#" + stats.placement() : "-"));
        sender.sendMessage(entry("Items aufgesammelt", stats.itemsPickedUp()));
        sender.sendMessage(entry("Items gecraftet", stats.itemsCrafted()));
        sender.sendMessage(entry("Gespielte Spiele", stats.gamesPlayed()));
        sender.sendMessage(entry("Gewonnene Spiele", stats.gamesWon()));
        sender.sendMessage(entry("Siegeswahrscheinlichkeit", stats.winRate() + "%"));
        sender.sendMessage(header);
    }

    private static Component entry(String name, Object value) {
        return Messages.join(NamedTextColor.GRAY, " ", name, Messages.text(": ", NamedTextColor.DARK_GRAY), Messages.hl(value));
    }
}
