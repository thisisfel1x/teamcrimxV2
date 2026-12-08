package de.fel1x.teamcrimx.cloud.hub;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * Chat components as JSON for the proxy; the controller has no Adventure. Same look as
 * {@code Messages} of the plugins: prefix, dark gray dot, gray text.
 */
public final class ChatJson {

    private ChatJson() {
    }

    /** {@code teamcrimxDE ● message} */
    public static String network(String message) {
        JsonArray extra = new JsonArray();
        extra.add(text("teamcrimx", "aqua", false));
        extra.add(text("DE", "aqua", true));
        extra.add(text(" ● ", "dark_gray", false));
        extra.add(text(message, "gray", false));
        JsonObject root = new JsonObject();
        root.addProperty("text", "");
        root.addProperty("italic", false);
        root.add("extra", extra);
        return root.toString();
    }

    /** A single line in one color, e.g. a kick reason */
    public static String plain(String message, String color) {
        return text(message, color, false).toString();
    }

    private static JsonObject text(String text, String color, boolean bold) {
        JsonObject object = new JsonObject();
        object.addProperty("text", text);
        object.addProperty("color", color);
        object.addProperty("bold", bold);
        return object;
    }
}
