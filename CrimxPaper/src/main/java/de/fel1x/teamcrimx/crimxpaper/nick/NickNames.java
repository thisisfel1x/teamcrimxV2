package de.fel1x.teamcrimx.crimxpaper.nick;

import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * Generates nicknames from two word lists of the config ({@code nick.first-words}, {@code nick.second-words}),
 * optionally followed by a number. Only valid Minecraft names come out (3-16 letters, digits, underscore).
 */
public final class NickNames {

    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final List<String> FALLBACK_FIRST = List.of("Flink", "Leise", "Wild", "Kalt", "Wach", "Klug", "Mutig", "Frech");
    private static final List<String> FALLBACK_SECOND = List.of("Fuchs", "Dachs", "Falke", "Otter", "Luchs", "Rabe", "Wolf", "Igel");

    private final List<String> first;
    private final List<String> second;
    private final int numberChance;

    public NickNames(@Nullable ConfigurationSection config) {
        List<String> first = config != null ? config.getStringList("first-words") : List.of();
        List<String> second = config != null ? config.getStringList("second-words") : List.of();
        this.first = first.isEmpty() ? FALLBACK_FIRST : first;
        this.second = second.isEmpty() ? FALLBACK_SECOND : second;
        this.numberChance = config != null ? config.getInt("number-chance", 60) : 60;
    }

    /** @return a random valid name; it can still belong to somebody, the caller checks that */
    public String next() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder name = new StringBuilder()
                    .append(this.first.get(random.nextInt(this.first.size())))
                    .append(this.second.get(random.nextInt(this.second.size())));
            if (random.nextInt(100) < this.numberChance) {
                name.append(random.nextInt(1, 100));
            }
            if (VALID.matcher(name).matches()) {
                return name.toString();
            }
        }
        return "Spieler" + random.nextInt(1000, 10000);
    }
}
