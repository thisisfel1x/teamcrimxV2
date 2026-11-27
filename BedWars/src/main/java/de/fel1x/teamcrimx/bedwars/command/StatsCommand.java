package de.fel1x.teamcrimx.bedwars.command;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.stats.Stats;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * {@code /stats [spieler]}
 */
public class StatsCommand implements TabExecutor {

    private final BedWars bedWars;

    public StatsCommand(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            BedWarsGame game = this.bedWars.getGameOrNull();
            BedWarsPlayer bedWarsPlayer = sender instanceof Player player && game != null ? game.get(player) : null;
            if (bedWarsPlayer == null || !bedWarsPlayer.isLoaded()) {
                sender.sendMessage(Messages.error(BedWars.PREFIX, "Deine Statistiken werden noch geladen"));
            } else {
                this.send(sender, sender.getName(), bedWarsPlayer.getStats());
            }
            return true;
        }

        String name = args[0];
        Tasks.async(() -> {
            UUID uniqueId = CrimxAPI.get().network().getUniqueId(name);
            Stats stats = uniqueId != null ? this.bedWars.getStatsService().getStats(uniqueId) : null;
            if (stats == null) {
                sender.sendMessage(Messages.error(BedWars.PREFIX, "Dieser Spieler hat noch nie BedWars gespielt"));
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
        sender.sendMessage(entry("Tode", stats.deaths()));
        sender.sendMessage(entry("K/D", stats.kd()));
        sender.sendMessage(entry("Zerstörte Betten", stats.bedsDestroyed()));
        sender.sendMessage(entry("Gespielte Spiele", stats.gamesPlayed()));
        sender.sendMessage(entry("Gewonnene Spiele", stats.gamesWon()));
        sender.sendMessage(entry("Siegeswahrscheinlichkeit", stats.winRate() + "%"));
        sender.sendMessage(header);
    }

    private static Component entry(String name, Object value) {
        return Messages.join(NamedTextColor.GRAY, " ", name, Messages.text(": ", NamedTextColor.DARK_GRAY), Messages.hl(value));
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return args.length == 1 ? Bukkit.getOnlinePlayers().stream().map(Player::getName)
                .filter(name -> name.toLowerCase().startsWith(args[0].toLowerCase())).toList() : List.of();
    }
}
