package de.fel1x.teamcrimx.cloud.protocol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.ToNumberPolicy;

import java.util.HashMap;
import java.util.Map;

/**
 * Turns packets into JSON text frames and back. Thread safe.
 */
public final class PacketCodec {

    /** Frames above this size are rejected (a full registry of a large network stays far below) */
    public static final int MAX_FRAME_CHARS = 4 * 1024 * 1024;

    private static final Gson GSON = new GsonBuilder()
            // whole numbers stay Long, so int properties survive the round trip
            .setObjectToNumberStrategy(ToNumberPolicy.LONG_OR_DOUBLE)
            .disableHtmlEscaping()
            .create();
    private static final Map<String, Class<? extends Packet>> TYPES = new HashMap<>();

    static {
        for (Class<?> type : Packet.class.getPermittedSubclasses()) {
            TYPES.put(type.getSimpleName(), type.asSubclass(Packet.class));
        }
    }

    private PacketCodec() {
    }

    public static String encode(Packet packet) {
        JsonObject frame = new JsonObject();
        frame.addProperty("type", packet.getClass().getSimpleName());
        frame.add("data", GSON.toJsonTree(packet));
        return GSON.toJson(frame);
    }

    /**
     * @throws JsonParseException if the frame is too large, no JSON or of an unknown type
     */
    public static Packet decode(String text) {
        if (text.length() > MAX_FRAME_CHARS) {
            throw new JsonParseException("Frame too large: " + text.length() + " chars");
        }
        JsonElement element = JsonParser.parseString(text);
        if (!(element instanceof JsonObject frame) || !frame.has("type") || !frame.has("data")) {
            throw new JsonParseException("Not a packet");
        }
        Class<? extends Packet> type = TYPES.get(frame.get("type").getAsString());
        if (type == null) {
            throw new JsonParseException("Unknown packet " + frame.get("type").getAsString());
        }
        Packet packet = GSON.fromJson(frame.get("data"), type);
        if (packet == null) {
            throw new JsonParseException("Empty packet");
        }
        return packet;
    }

    /** The configured Gson, for files written next to the protocol (e.g. the server descriptor) */
    public static Gson gson() {
        return GSON;
    }
}
