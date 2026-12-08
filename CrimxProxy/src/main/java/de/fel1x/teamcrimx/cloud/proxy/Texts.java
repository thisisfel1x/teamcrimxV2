package de.fel1x.teamcrimx.cloud.proxy;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

/** Chat lines in the format of the network: prefix, dark gray dot, gray text */
public final class Texts {

    private static final Component SEPARATOR = Component.text(" ● ", NamedTextColor.DARK_GRAY);
    private static final Component CLOUD = Component.text("Cloud", NamedTextColor.AQUA);
    private static final Component NETWORK = Component.text("teamcrimx", NamedTextColor.AQUA)
            .append(Component.text("DE", NamedTextColor.AQUA, TextDecoration.BOLD));

    private Texts() {
    }

    /** Output of a cloud command */
    public static Component cloud(String line) {
        return Component.text().append(CLOUD).append(SEPARATOR).append(Component.text(line, NamedTextColor.GRAY)).build();
    }

    public static Component info(String line) {
        return Component.text().append(NETWORK).append(SEPARATOR).append(Component.text(line, NamedTextColor.GRAY)).build();
    }

    public static Component error(String line) {
        return Component.text().append(NETWORK).append(SEPARATOR).append(Component.text(line, NamedTextColor.RED)).build();
    }
}
