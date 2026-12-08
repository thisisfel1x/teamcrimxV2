package de.fel1x.teamcrimx.cloud.config;

import org.snakeyaml.engine.v2.api.Dump;
import org.snakeyaml.engine.v2.api.DumpSettings;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.common.FlowStyle;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads and writes YAML files with SnakeYAML Engine (YAML 1.2). Only plain maps, lists and
 * scalars are created - no arbitrary objects, so loading files is safe.
 */
public final class Yaml {

    private Yaml() {
    }

    /** @return the top level map of the file, empty if the file does not exist */
    public static Map<String, Object> read(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            return new LinkedHashMap<>();
        }
        LoadSettings settings = LoadSettings.builder().setLabel(file.toString()).setAllowDuplicateKeys(false)
                .setMaxAliasesForCollections(10).build();
        Object loaded = new Load(settings).loadFromString(Files.readString(file));
        return loaded instanceof Map<?, ?> map ? stringKeys(map) : new LinkedHashMap<>();
    }

    /** Writes the map atomically (temporary file, then move) */
    public static void write(Path file, Map<String, Object> values) throws IOException {
        DumpSettings settings = DumpSettings.builder().setDefaultFlowStyle(FlowStyle.BLOCK).setIndent(2)
                .setIndicatorIndent(0).build();
        String text = new Dump(settings).dumpToString(values);
        Path parent = file.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path temp = Files.createTempFile(parent, file.getFileName().toString(), ".tmp");
        Files.writeString(temp, text);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static Map<String, Object> stringKeys(Map<?, ?> map) {
        Map<String, Object> result = new LinkedHashMap<>();
        map.forEach((key, value) -> result.put(String.valueOf(key), value instanceof Map<?, ?> nested ? stringKeys(nested) : value));
        return result;
    }

    // ---------------------------------------------------------------- typed access

    public static String string(Map<String, Object> map, String key, String fallback) {
        Object value = map.get(key);
        return value != null ? value.toString() : fallback;
    }

    public static int integer(Map<String, Object> map, String key, int fallback) {
        return map.get(key) instanceof Number number ? number.intValue() : fallback;
    }

    public static boolean bool(Map<String, Object> map, String key, boolean fallback) {
        return map.get(key) instanceof Boolean value ? value : fallback;
    }

    public static List<String> strings(Map<String, Object> map, String key) {
        return map.get(key) instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> section(Map<String, Object> map, String key) {
        return map.get(key) instanceof Map<?, ?> nested ? (Map<String, Object>) nested : new LinkedHashMap<>();
    }

    /** @return only text, number and boolean values of a section */
    public static Map<String, Object> simpleValues(Map<String, Object> map, String key) {
        Map<String, Object> result = new LinkedHashMap<>();
        section(map, key).forEach((name, value) -> {
            if (value instanceof String || value instanceof Number || value instanceof Boolean) {
                result.put(name, value);
            }
        });
        return result;
    }

    public static @Nullable Object get(Map<String, Object> map, String key) {
        return map.get(key);
    }
}
