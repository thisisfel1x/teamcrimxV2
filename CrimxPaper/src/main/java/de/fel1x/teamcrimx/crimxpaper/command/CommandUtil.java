package de.fel1x.teamcrimx.crimxpaper.command;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

final class CommandUtil {

    private CommandUtil() {
    }

    /** Sub commands which start with the typed text */
    static List<String> complete(String typed, String... options) {
        String lower = typed.toLowerCase(Locale.ROOT);
        return Arrays.stream(options).filter(option -> option.startsWith(lower)).toList();
    }

    /** Names of the online players of this server which start with the typed text */
    static List<String> completePlayers(String typed) {
        String lower = typed.toLowerCase(Locale.ROOT);
        return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
