package de.fel1x.teamcrimx.mlgwars.commands;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.objects.Stats;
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
 * {@code /stats [player]} - own statistics come from memory, others are loaded asynchronously.
 */
public class StatsCommand implements CommandExecutor {

    private final MlgWars mlgWars;

    public StatsCommand(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            GamePlayer gamePlayer = sender instanceof Player player
                    ? this.mlgWars.getData().getGamePlayers().get(player.getUniqueId()) : null;
            if (gamePlayer == null || !gamePlayer.isLoaded()) {
                sender.sendMessage(Messages.error(Prefix.MLGWARS, "Deine Statistiken werden noch geladen"));
            } else {
                this.send(sender, sender.getName(), gamePlayer.getStats());
            }
            return true;
        }

        String name = args[0];
        Tasks.async(() -> {
            UUID uniqueId = CrimxAPI.get().network().getUniqueId(name);
            Stats stats = uniqueId != null ? this.mlgWars.getStatsService().getStats(uniqueId) : null;
            if (stats == null) {
                sender.sendMessage(Messages.error(Prefix.MLGWARS, "Dieser Spieler hat noch nie MlgWars gespielt"));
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
        sender.sendMessage(entry("Kills", stats.kills()));
        sender.sendMessage(entry("Deaths", stats.deaths()));
        sender.sendMessage(entry("K/D", stats.kd()));
        sender.sendMessage(entry("Gespielte Spiele", stats.gamesPlayed()));
        sender.sendMessage(entry("Gewonnene Spiele", stats.gamesWon()));
        sender.sendMessage(entry("Siegeswahrscheinlichkeit", stats.winRate() + "%"));
        sender.sendMessage(header);
    }

    private static Component entry(String name, Object value) {
        return Messages.join(NamedTextColor.GRAY, " ", name, Messages.text(": ", NamedTextColor.DARK_GRAY), Messages.hl(value));
    }
}
