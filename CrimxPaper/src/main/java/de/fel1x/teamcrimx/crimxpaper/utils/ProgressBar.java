package de.fel1x.teamcrimx.crimxpaper.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

public final class ProgressBar {

    private ProgressBar() {
    }

    /**
     * @return {@code totalBars} symbols of which {@code current / max} are drawn in the completed color
     */
    public static Component of(int current, int max, int totalBars, char symbol, TextColor completed, TextColor remaining) {
        int done = max <= 0 ? 0 : Math.clamp((long) totalBars * current / max, 0, totalBars);
        return Component.text()
                .append(Component.text(String.valueOf(symbol).repeat(done), completed))
                .append(Component.text(String.valueOf(symbol).repeat(totalBars - done), remaining))
                .build();
    }
}
