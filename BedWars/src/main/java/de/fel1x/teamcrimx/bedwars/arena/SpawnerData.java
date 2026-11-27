package de.fel1x.teamcrimx.bedwars.arena;

import de.fel1x.teamcrimx.crimxpaper.world.Position;
import org.bson.Document;

/**
 * A resource spawner. The position is the middle of the block above the spawner block.
 */
public record SpawnerData(ResourceType type, Position position) {

    public Document toDocument() {
        return new Document("type", this.type.name()).append("position", this.position.toDocument());
    }

    public static SpawnerData fromDocument(Document document) {
        return new SpawnerData(ResourceType.valueOf(document.getString("type")),
                Position.fromDocument(document.get("position", Document.class)));
    }
}
