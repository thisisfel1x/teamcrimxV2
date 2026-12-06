package de.fel1x.teamcrimx.crimxpaper.game.match;

import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * What a new match should be.
 *
 * @param id         network wide name, {@code null} to get a new one ({@code MatchIds})
 * @param variant    quick join variant (e.g. {@code bedwars-8x1})
 * @param properties values of the variant (mode, size, forced map, ...), same keys as the start
 *                   properties of a server
 */
public record MatchSpec(@Nullable String id, String variant, Map<String, Object> properties) {

    public MatchSpec {
        properties = Map.copyOf(properties);
    }

    public MatchSpec withId(String id) {
        return new MatchSpec(id, this.variant, this.properties);
    }

    public @Nullable String stringProperty(String key) {
        Object value = this.properties.get(key);
        return value != null ? value.toString() : null;
    }
}
