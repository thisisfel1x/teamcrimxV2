package de.fel1x.teamcrimx.cloud.task;

import de.fel1x.teamcrimx.cloud.config.Yaml;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A kind of server ({@code tasks/<name>.yml}): what to start, from which templates, how many.
 *
 * @param templates    copied in this order after the templates of the groups ({@code <prefix>/<name>})
 * @param minServices  servers kept running at all times
 * @param maxServices  most servers at the same time, -1 = no limit
 * @param staticServer folder survives a stop ({@code static/<server>}), templates are copied only once
 * @param lobby        players are sent here on login and as fallback
 * @param maintenance  only players with the bypass permission may join
 * @param port         fixed port (proxies, e.g. 25565), 0 = next free port
 * @param properties   default start properties, overridden by the ones of a start request
 */
public record Task(String name, Software software, int memory, List<String> jvmFlags, List<String> templates,
                   List<String> groups, int minServices, int maxServices, boolean staticServer, boolean lobby,
                   boolean maintenance, int port, Map<String, Object> properties) {

    /** group with the files every Paper server needs (CrimxAPI, CrimxUtils, LuckPerms) */
    public static final String PAPER_GROUP = "paper";

    public Task {
        jvmFlags = List.copyOf(jvmFlags);
        templates = List.copyOf(templates);
        groups = List.copyOf(groups);
        properties = Map.copyOf(properties);
    }

    /**
     * A new task with sensible defaults for its software, laid out like the default tasks: Paper and
     * AdvancedSlimePaper get the shared files through the group {@code paper}, a proxy the template
     * {@code global/velocity}.
     */
    public static Task create(String name, Software software, int memory) {
        boolean proxy = software.isProxy();
        String own = name.toLowerCase(Locale.ROOT) + "/default";
        return new Task(name, software, memory, List.of(),
                proxy ? List.of("global/velocity", own) : List.of(own),
                proxy ? List.of() : List.of(PAPER_GROUP), proxy ? 1 : 0, proxy ? 1 : -1, proxy, false, false,
                proxy ? 25565 : 0, Map.of());
    }

    static Task fromYaml(String name, Map<String, Object> map) {
        Software software = Software.byId(Yaml.string(map, "software", "paper"));
        return new Task(name, software != null ? software : Software.PAPER,
                Math.max(256, Yaml.integer(map, "memory", 1024)),
                Yaml.strings(map, "jvm-flags"),
                Yaml.strings(map, "templates").stream().filter(Names::isValidTemplate).toList(),
                Yaml.strings(map, "groups").stream().filter(Names::isValid).toList(),
                Math.max(0, Yaml.integer(map, "min-services", 0)),
                Yaml.integer(map, "max-services", -1),
                Yaml.bool(map, "static", false),
                Yaml.bool(map, "lobby", false),
                Yaml.bool(map, "maintenance", false),
                Yaml.integer(map, "port", 0),
                Yaml.simpleValues(map, "properties"));
    }

    Map<String, Object> toYaml() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("software", this.software.id());
        map.put("memory", this.memory);
        map.put("jvm-flags", new ArrayList<>(this.jvmFlags));
        map.put("templates", new ArrayList<>(this.templates));
        map.put("groups", new ArrayList<>(this.groups));
        map.put("min-services", this.minServices);
        map.put("max-services", this.maxServices);
        map.put("static", this.staticServer);
        map.put("lobby", this.lobby);
        map.put("maintenance", this.maintenance);
        map.put("port", this.port);
        map.put("properties", new LinkedHashMap<>(this.properties));
        return map;
    }

    public boolean isProxy() {
        return this.software.isProxy();
    }

    // ---------------------------------------------------------------- changes

    public Task withTemplates(List<String> templates) {
        return new Task(this.name, this.software, this.memory, this.jvmFlags, templates, this.groups, this.minServices,
                this.maxServices, this.staticServer, this.lobby, this.maintenance, this.port, this.properties);
    }

    public Task withGroups(List<String> groups) {
        return new Task(this.name, this.software, this.memory, this.jvmFlags, this.templates, groups, this.minServices,
                this.maxServices, this.staticServer, this.lobby, this.maintenance, this.port, this.properties);
    }

    public Task withMaintenance(boolean maintenance) {
        return new Task(this.name, this.software, this.memory, this.jvmFlags, this.templates, this.groups, this.minServices,
                this.maxServices, this.staticServer, this.lobby, maintenance, this.port, this.properties);
    }

    /**
     * Changes one setting by its YAML key.
     *
     * @throws IllegalArgumentException if the key is unknown or the value invalid
     */
    public Task with(String key, String value) {
        Map<String, Object> map = this.toYaml();
        Object parsed = switch (key) {
            case "software" -> {
                if (Software.byId(value) == null) {
                    throw new IllegalArgumentException("Unbekannte Software: " + value);
                }
                yield value.toLowerCase(Locale.ROOT);
            }
            case "memory", "min-services", "max-services", "port" -> parseInt(value);
            case "static", "lobby", "maintenance" -> parseBoolean(value);
            case "jvm-flags" -> value.isBlank() ? List.of() : List.of(value.trim().split("\\s+"));
            default -> {
                if (key.startsWith("properties.") && key.length() > "properties.".length()) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> properties = (Map<String, Object>) map.get("properties");
                    String property = key.substring("properties.".length());
                    if (value.isEmpty()) {
                        properties.remove(property);
                    } else {
                        properties.put(property, parseProperty(value));
                    }
                    yield properties;
                }
                throw new IllegalArgumentException("Unbekannte Einstellung: " + key);
            }
        };
        map.put(key.startsWith("properties.") ? "properties" : key, parsed);
        return fromYaml(this.name, map);
    }

    /** {@code true}/{@code false} become booleans, whole numbers longs, everything else text */
    public static Object parseProperty(String value) {
        if (value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false")) {
            return Boolean.parseBoolean(value);
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return value;
        }
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Keine Zahl: " + value);
        }
    }

    private static boolean parseBoolean(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "true", "an", "ja", "on" -> true;
            case "false", "aus", "nein", "off" -> false;
            default -> throw new IllegalArgumentException("Erwartet true oder false: " + value);
        };
    }
}
