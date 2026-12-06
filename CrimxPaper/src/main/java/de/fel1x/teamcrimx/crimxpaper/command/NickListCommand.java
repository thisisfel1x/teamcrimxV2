package de.fel1x.teamcrimx.crimxpaper.command;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.nick.Nick;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;

/**
 * {@code /nicklist}: who is nicked on this server, for players with {@code crimxapi.nick.see}.
 */
public class NickListCommand implements TabExecutor {

    private final CrimxPaper plugin;

    public NickListCommand(CrimxPaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        Collection<Nick> nicks = this.plugin.getNickManager().getAll();
        if (nicks.isEmpty()) {
            sender.sendMessage(Messages.info(Prefix.NICK, "Auf diesem Server ist niemand genickt"));
            return true;
        }
        sender.sendMessage(Messages.info(Prefix.NICK, "Genickte Spieler auf diesem Server:"));
        for (Nick nick : nicks) {
            sender.sendMessage(Component.text().append(Prefix.BULLET)
                    .append(Component.text(nick.nickName(), NamedTextColor.DARK_PURPLE))
                    .append(Prefix.SEPARATOR)
                    .append(Component.text(nick.realName(), NamedTextColor.YELLOW)).build());
        }
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
