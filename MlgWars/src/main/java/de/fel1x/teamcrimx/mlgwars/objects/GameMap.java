package de.fel1x.teamcrimx.mlgwars.objects;

import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.mlgwars.enums.Size;
import org.bson.Document;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A map: stored in the {@code mlgwars_maps} collection, the world is a slime world
 * ({@link de.fel1x.teamcrimx.mlgwars.maphandler.MapManager}).
 *
 * @param positions spawns {@code 1..n}, {@code spectator}, {@code loc1}/{@code loc2} (map region)
 *                  and {@code middle1}/{@code middle2} (middle region), all without world
 */
public record GameMap(String name, String builder, Size size, Map<String, Position> positions) {

    public static final List<String> REGION_KEYS = List.of("spectator", "loc1", "loc2", "middle1", "middle2");

    public GameMap {
        positions = Map.copyOf(positions);
    }

    public @Nullable Position position(String key) {
        return this.positions.get(key);
    }

    /** @return the keys of all positions the map still needs, empty if it is complete */
    public List<String> missing() {
        List<String> missing = new ArrayList<>();
        for (String key : REGION_KEYS) {
            if (!this.positions.containsKey(key)) {
                missing.add(key);
            }
        }
        for (int i = 1; i <= this.size.getMaxTeams(); i++) {
            if (!this.positions.containsKey(String.valueOf(i))) {
                missing.add("Spawn " + i);
            }
        }
        return missing;
    }

    public GameMap withPosition(String key, Position position) {
        Map<String, Position> copy = new HashMap<>(this.positions);
        copy.put(key, position);
        return new GameMap(this.name, this.builder, this.size, copy);
    }

    public GameMap withBuilder(String builder) {
        return new GameMap(this.name, builder, this.size, this.positions);
    }

    public Document toDocument() {
        Document positions = new Document();
        this.positions.forEach((key, position) -> positions.append(key, position.toDocument()));
        return new Document("_id", this.name).append("builder", this.builder).append("size", this.size.getName())
                .append("positions", positions);
    }

    public static @Nullable GameMap fromDocument(Document document) {
        Size size = Size.byName(document.getString("size"));
        if (size == null) {
            return null;
        }
        Map<String, Position> positions = new HashMap<>();
        if (document.get("positions") instanceof Document stored) {
            stored.forEach((key, value) -> {
                if (value instanceof Document position) {
                    positions.put(key, Position.fromDocument(position));
                }
            });
        }
        return new GameMap(document.getString("_id"), document.get("builder", "Unbekannt"), size, positions);
    }
}
