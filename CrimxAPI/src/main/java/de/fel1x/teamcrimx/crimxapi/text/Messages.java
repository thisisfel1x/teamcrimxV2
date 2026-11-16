package de.fel1x.teamcrimx.crimxapi.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Builders for chat messages in the network style. Plain strings are rendered in the base color,
 * components keep their own color:
 * <pre>{@code Messages.info(Prefix.COINS, "Du besitzt ", Messages.hl("500 Coins"))}</pre>
 */
public final class Messages {

    public static final TextColor BASE = NamedTextColor.GRAY;
    public static final TextColor HIGHLIGHT = NamedTextColor.YELLOW;
    public static final TextColor ERROR = NamedTextColor.RED;
    public static final TextColor SUCCESS = NamedTextColor.GREEN;

    private Messages() {
    }

    /** Gray message with highlighted parts */
    public static Component info(Component prefix, Object... parts) {
        return build(prefix, BASE, parts);
    }

    /** Red message */
    public static Component error(Component prefix, Object... parts) {
        return build(prefix, ERROR, parts);
    }

    /** Green message */
    public static Component success(Component prefix, Object... parts) {
        return build(prefix, SUCCESS, parts);
    }

    /** Highlighted (yellow) text */
    public static Component hl(Object text) {
        return Component.text(String.valueOf(text), HIGHLIGHT);
    }

    public static Component text(Object text, TextColor color) {
        return Component.text(String.valueOf(text), color);
    }

    /** Text without the italic style items apply to custom names and lore */
    public static Component item(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    /** {@code ● Name} - the style of every item name in inventories */
    public static Component itemName(String text, TextColor color) {
        return Component.text().decoration(TextDecoration.ITALIC, false)
                .append(Prefix.BULLET).append(Component.text(text, color)).build();
    }

    /** Joins strings (base color) and components (own color) without a prefix */
    public static Component join(TextColor baseColor, Object... parts) {
        TextComponent.Builder builder = Component.text().color(baseColor).decoration(TextDecoration.ITALIC, false);
        append(builder, parts);
        return builder.build();
    }

    private static Component build(Component prefix, TextColor baseColor, Object... parts) {
        TextComponent.Builder body = Component.text().color(baseColor);
        append(body, parts);
        return Component.text().decoration(TextDecoration.ITALIC, false).append(prefix).append(body).build();
    }

    private static void append(TextComponent.Builder builder, Object... parts) {
        for (Object part : parts) {
            if (part instanceof ComponentLike component) {
                builder.append(component);
            } else {
                builder.append(Component.text(String.valueOf(part)));
            }
        }
    }
}
