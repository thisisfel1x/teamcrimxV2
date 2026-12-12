package de.fel1x.teamcrimx.cloud.proxy;

import de.fel1x.teamcrimx.cloud.protocol.CommandText;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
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

    /** Output of a cloud command, with the markers of {@link CommandText} as colors */
    public static Component cloud(String line) {
        TextComponent.Builder builder = Component.text().append(CLOUD).append(SEPARATOR);
        boolean error = CommandText.isError(line);
        NamedTextColor base = error ? NamedTextColor.RED : NamedTextColor.GRAY;
        NamedTextColor color = base;
        StringBuilder part = new StringBuilder();
        for (int i = error ? 1 : 0; i < line.length(); i++) {
            char c = line.charAt(i);
            NamedTextColor next = switch (c) {
                case CommandText.HIGHLIGHT -> NamedTextColor.YELLOW;
                case CommandText.MUTED -> NamedTextColor.DARK_GRAY;
                case CommandText.RESET -> base;
                default -> null;
            };
            if (next == null) {
                part.append(c);
                continue;
            }
            if (!part.isEmpty()) {
                builder.append(Component.text(part.toString(), color));
                part.setLength(0);
            }
            color = next;
        }
        if (!part.isEmpty()) {
            builder.append(Component.text(part.toString(), color));
        }
        return builder.build();
    }

    public static Component info(String line) {
        return Component.text().append(NETWORK).append(SEPARATOR).append(Component.text(line, NamedTextColor.GRAY)).build();
    }

    public static Component error(String line) {
        return Component.text().append(NETWORK).append(SEPARATOR).append(Component.text(line, NamedTextColor.RED)).build();
    }
}
