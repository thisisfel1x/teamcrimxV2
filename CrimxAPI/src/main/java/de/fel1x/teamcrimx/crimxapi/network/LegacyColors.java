package de.fel1x.teamcrimx.crimxapi.network;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * CloudNet permission groups store their colors as legacy codes ({@code &c}). This is the only
 * place where those codes are read - everything that leaves the API is an Adventure component.
 */
public final class LegacyColors {

    private static final String CODES = "0123456789abcdef";
    private static final NamedTextColor[] COLORS = {
            NamedTextColor.BLACK, NamedTextColor.DARK_BLUE, NamedTextColor.DARK_GREEN, NamedTextColor.DARK_AQUA,
            NamedTextColor.DARK_RED, NamedTextColor.DARK_PURPLE, NamedTextColor.GOLD, NamedTextColor.GRAY,
            NamedTextColor.DARK_GRAY, NamedTextColor.BLUE, NamedTextColor.GREEN, NamedTextColor.AQUA,
            NamedTextColor.RED, NamedTextColor.LIGHT_PURPLE, NamedTextColor.YELLOW, NamedTextColor.WHITE
    };

    private LegacyColors() {
    }

    /**
     * @return the last color code ({@code &x} or {@code §x}) found in {@code legacy}
     */
    public static TextColor lastColor(String legacy, TextColor fallback) {
        if (legacy == null) {
            return fallback;
        }
        for (int i = legacy.length() - 2; i >= 0; i--) {
            char marker = legacy.charAt(i);
            if (marker != '&' && marker != '§') {
                continue;
            }
            int index = CODES.indexOf(Character.toLowerCase(legacy.charAt(i + 1)));
            if (index >= 0) {
                return COLORS[index];
            }
        }
        return fallback;
    }
}
