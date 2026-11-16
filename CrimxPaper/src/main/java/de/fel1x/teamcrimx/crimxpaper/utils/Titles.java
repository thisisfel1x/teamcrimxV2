package de.fel1x.teamcrimx.crimxpaper.utils;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.util.Ticks;

public final class Titles {

    private Titles() {
    }

    /**
     * Shows a title. All durations are in ticks.
     */
    public static void send(Audience audience, Component title, Component subtitle, int fadeIn, int stay, int fadeOut) {
        audience.showTitle(Title.title(title, subtitle,
                Title.Times.times(Ticks.duration(fadeIn), Ticks.duration(stay), Ticks.duration(fadeOut))));
    }

    public static void sendTitle(Audience audience, Component title, int fadeIn, int stay, int fadeOut) {
        send(audience, title, Component.empty(), fadeIn, stay, fadeOut);
    }

    public static void sendSubtitle(Audience audience, Component subtitle, int fadeIn, int stay, int fadeOut) {
        send(audience, Component.empty(), subtitle, fadeIn, stay, fadeOut);
    }
}
