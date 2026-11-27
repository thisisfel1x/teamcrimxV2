package de.fel1x.teamcrimx.crimxpaper.game.stats;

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
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;

/**
 * {@code /stats [spieler]} - own statistics come from memory, others are loaded asynchronously.
 */
public class StatsCommand implements TabExecutor {

    /** One line of the output */
    public record Line(String label, Function<PlayerStats, Object> value) {
    }

    private final Component prefix;
    private final String game;
    private final StatsRepository repository;
    private final Function<Player, @Nullable PlayerStats> loaded;
    private final List<Line> lines;

    /**
     * @param game   name of the game for "hat noch nie ... gespielt"
     * @param loaded statistics of an online player kept in memory, {@code null} while loading
     */
    public StatsCommand(Component prefix, String game, StatsRepository repository,
                        Function<Player, @Nullable PlayerStats> loaded, List<Line> lines) {
        this.prefix = prefix;
        this.game = game;
        this.repository = repository;
        this.loaded = loaded;
        this.lines = List.copyOf(lines);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            PlayerStats stats = sender instanceof Player player ? this.loaded.apply(player) : null;
            if (stats == null) {
                sender.sendMessage(Messages.error(this.prefix, "Deine Statistiken werden noch geladen"));
            } else {
                this.send(sender, sender.getName(), stats);
            }
            return true;
        }

        String name = args[0];
        Tasks.async(() -> {
            UUID uniqueId = CrimxAPI.get().network().getUniqueId(name);
            PlayerStats stats = uniqueId != null ? this.repository.get(uniqueId) : null;
            if (stats == null) {
                sender.sendMessage(Messages.error(this.prefix, "Dieser Spieler hat noch nie " + this.game + " gespielt"));
            } else {
                this.send(sender, name, stats);
            }
        });
        return true;
    }

    private void send(CommandSender sender, String name, PlayerStats stats) {
        Component line = Component.text("--------", NamedTextColor.GRAY, TextDecoration.STRIKETHROUGH);
        Component header = Component.text().append(line)
                .append(Messages.join(NamedTextColor.GRAY, " ", Messages.hl("Statistiken"), " von ", Messages.hl(name), " "))
                .append(line).build();

        sender.sendMessage(header);
        sender.sendMessage(entry("Position im Ranking", stats.placement() > 0 ? "#" + stats.placement() : "-"));
        for (Line entry : this.lines) {
            sender.sendMessage(entry(entry.label(), entry.value().apply(stats)));
        }
        sender.sendMessage(header);
    }

    private static Component entry(String name, Object value) {
        return Messages.join(NamedTextColor.GRAY, " ", name, Messages.text(": ", NamedTextColor.DARK_GRAY), Messages.hl(value));
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String typed = args[0].toLowerCase(Locale.ROOT);
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(name -> name.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
