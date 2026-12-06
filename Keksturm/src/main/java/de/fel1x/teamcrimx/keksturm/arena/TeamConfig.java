package de.fel1x.teamcrimx.keksturm.arena;

import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.crimxpaper.world.Region;
import de.fel1x.teamcrimx.keksturm.config.Names;
import org.bson.Document;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Where everything of one team is on the map. Filled step by step during the setup.
 */
public final class TeamConfig {

    private @Nullable Position spawn;
    private final Map<NpcType, Position> npcs = new EnumMap<>(NpcType.class);
    private @Nullable Position apprentice;
    /** tower blocks in the order they are built */
    private List<BlockPos> tower = new ArrayList<>();
    private final List<Region> machineAreas = new ArrayList<>();

    public @Nullable Position getSpawn() {
        return this.spawn;
    }

    public void setSpawn(@Nullable Position spawn) {
        this.spawn = spawn;
    }

    public Map<NpcType, Position> getNpcs() {
        return this.npcs;
    }

    /** @return where the apprentice stands while building */
    public @Nullable Position getApprentice() {
        return this.apprentice;
    }

    public void setApprentice(@Nullable Position apprentice) {
        this.apprentice = apprentice;
    }

    public List<BlockPos> getTower() {
        return this.tower;
    }

    public void setTower(List<BlockPos> tower) {
        this.tower = new ArrayList<>(tower);
    }

    public List<Region> getMachineAreas() {
        return this.machineAreas;
    }

    /**
     * @return what is still missing, empty if the team is complete
     */
    public List<String> getMissing() {
        List<String> missing = new ArrayList<>();
        if (this.spawn == null) {
            missing.add("Spawn");
        }
        for (NpcType type : NpcType.values()) {
            if (!this.npcs.containsKey(type)) {
                missing.add(type.getDisplayName());
            }
        }
        if (this.apprentice == null) {
            missing.add("Startpunkt " + Names.apprentice());
        }
        if (this.tower.isEmpty()) {
            missing.add("Turm");
        }
        if (this.machineAreas.isEmpty()) {
            missing.add("Maschinenfläche");
        }
        return missing;
    }

    public Document toDocument() {
        Document npcs = new Document();
        this.npcs.forEach((type, position) -> npcs.append(type.name(), position.toDocument()));
        Document document = new Document("npcs", npcs)
                .append("tower", this.tower.stream().map(BlockPos::toDocument).toList())
                .append("machineAreas", this.machineAreas.stream().map(Region::toDocument).toList());
        if (this.spawn != null) {
            document.append("spawn", this.spawn.toDocument());
        }
        if (this.apprentice != null) {
            document.append("apprentice", this.apprentice.toDocument());
        }
        return document;
    }

    public static TeamConfig fromDocument(Document document) {
        TeamConfig config = new TeamConfig();
        if (document.get("spawn") instanceof Document spawn) {
            config.spawn = Position.fromDocument(spawn);
        }
        if (document.get("apprentice") instanceof Document apprentice) {
            config.apprentice = Position.fromDocument(apprentice);
        }
        if (document.get("npcs") instanceof Document npcs) {
            for (NpcType type : NpcType.values()) {
                if (npcs.get(type.name()) instanceof Document position) {
                    config.npcs.put(type, Position.fromDocument(position));
                }
            }
        }
        for (Document block : document.getList("tower", Document.class, List.of())) {
            config.tower.add(BlockPos.fromDocument(block));
        }
        for (Document area : document.getList("machineAreas", Document.class, List.of())) {
            config.machineAreas.add(Region.fromDocument(area));
        }
        return config;
    }
}
