package de.fel1x.teamcrimx.cloud.proxy;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * {@code plugins/crimxproxy/config.yml}: texts in MiniMessage. Missing keys fall back to the
 * defaults inside the jar.
 */
public record ProxyConfig(int maxPlayers, String tabHeader, String tabFooter, String motd, String maintenanceMotd,
                   String maintenanceVersion, String noLobby, String notConnected, String maintenance,
                   String maintenanceTask) {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    static ProxyConfig load(Path folder) throws IOException {
        Path file = folder.resolve("config.yml");
        Files.createDirectories(folder);
        Map<String, Object> defaults;
        try (InputStream in = ProxyConfig.class.getResourceAsStream("/config.yml")) {
            if (in == null) {
                throw new IOException("config.yml is missing in the jar");
            }
            byte[] bytes = in.readAllBytes();
            if (!Files.exists(file)) {
                Files.write(file, bytes);
            }
            defaults = parse(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
        }
        Map<String, Object> values = parse(Files.readString(file));
        return new ProxyConfig(
                number(values, defaults, "max-players"),
                text(values, defaults, "tablist", "header"),
                text(values, defaults, "tablist", "footer"),
                text(values, defaults, "motd", "normal"),
                text(values, defaults, "motd", "maintenance"),
                text(values, defaults, "motd", "maintenance-version"),
                text(values, defaults, "messages", "no-lobby"),
                text(values, defaults, "messages", "not-connected"),
                text(values, defaults, "messages", "maintenance"),
                text(values, defaults, "messages", "maintenance-task"));
    }

    public static Component render(String text, TagResolver... placeholders) {
        return MINI_MESSAGE.deserialize(text, placeholders);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parse(String text) {
        Object loaded = new Yaml(new SafeConstructor(new LoaderOptions())).load(text);
        return loaded instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    private static int number(Map<String, Object> values, Map<String, Object> defaults, String key) {
        Object value = values.get(key);
        return value instanceof Number number ? number.intValue() : ((Number) defaults.get(key)).intValue();
    }

    private static String text(Map<String, Object> values, Map<String, Object> defaults, String section, String key) {
        Object value = values.get(section) instanceof Map<?, ?> map ? map.get(key) : null;
        if (value == null) {
            value = ((Map<?, ?>) defaults.get(section)).get(key);
        }
        return String.valueOf(value);
    }
}
