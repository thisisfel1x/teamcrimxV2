package de.fel1x.teamcrimx.bedwars.arena;

import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.GameMode;
import de.fel1x.teamcrimx.crimxpaper.world.SlimeMaps;
import de.fel1x.teamcrimx.bedwars.game.TeamColor;
import org.bson.Document;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Everything the game needs to know about a map. Stored in the {@code bedwars_arenas}
 * collection; the world itself is a slime world in GridFS ({@link SlimeMaps}).
 */
public final class ArenaConfig {

    private final String name;
    private final GameMode mode;
    private String builder = "Unbekannt";
    private @Nullable BlockPos boundsMin;
    private @Nullable BlockPos boundsMax;
    private @Nullable Position spectator;
    private final List<SpawnerData> globalSpawners = new ArrayList<>();
    private final Map<TeamColor, TeamConfig> teams = new EnumMap<>(TeamColor.class);

    public ArenaConfig(String name, GameMode mode) {
        this.name = name;
        this.mode = mode;
        for (int i = 0; i < mode.getTeams(); i++) {
            this.teams.put(TeamColor.values()[i], new TeamConfig());
        }
    }

    public String getName() {
        return this.name;
    }

    /** @return name of the slime world */
    public String getWorldName() {
        return SlimeMaps.worldName(BedWars.WORLD_PREFIX, this.name);
    }

    public GameMode getMode() {
        return this.mode;
    }

    public String getBuilder() {
        return this.builder;
    }

    public void setBuilder(String builder) {
        this.builder = builder;
    }

    public @Nullable BlockPos getBoundsMin() {
        return this.boundsMin;
    }

    public @Nullable BlockPos getBoundsMax() {
        return this.boundsMax;
    }

    /**
     * Sets the playable area from two opposite corners.
     */
    public void setBounds(BlockPos first, BlockPos second) {
        this.boundsMin = new BlockPos(Math.min(first.x(), second.x()), Math.min(first.y(), second.y()), Math.min(first.z(), second.z()));
        this.boundsMax = new BlockPos(Math.max(first.x(), second.x()), Math.max(first.y(), second.y()), Math.max(first.z(), second.z()));
    }

    public boolean isInside(int x, int y, int z) {
        return this.boundsMin != null && this.boundsMax != null
                && x >= this.boundsMin.x() && x <= this.boundsMax.x()
                && y >= this.boundsMin.y() && y <= this.boundsMax.y()
                && z >= this.boundsMin.z() && z <= this.boundsMax.z();
    }

    public @Nullable Position getSpectator() {
        return this.spectator;
    }

    public void setSpectator(Position spectator) {
        this.spectator = spectator;
    }

    public List<SpawnerData> getGlobalSpawners() {
        return this.globalSpawners;
    }

    public Map<TeamColor, TeamConfig> getTeams() {
        return this.teams;
    }

    /**
     * @return what is still missing before the map can be played, empty if it is complete
     */
    public List<String> validate() {
        List<String> missing = new ArrayList<>();
        if (this.boundsMin == null || this.boundsMax == null) {
            missing.add("Spielbereich (2 Ecken)");
        }
        if (this.spectator == null) {
            missing.add("Spectator-Spawn");
        }
        this.teams.forEach((color, team) -> team.getMissing()
                .forEach(entry -> missing.add("Team " + color.getDisplayName() + ": " + entry)));
        return missing;
    }

    public Document toDocument() {
        Document teams = new Document();
        this.teams.forEach((color, team) -> teams.append(color.name(), team.toDocument()));

        Document document = new Document("_id", this.name)
                .append("mode", this.mode.getName())
                .append("builder", this.builder)
                .append("globalSpawners", this.globalSpawners.stream().map(SpawnerData::toDocument).toList())
                .append("teams", teams);
        if (this.boundsMin != null && this.boundsMax != null) {
            document.append("boundsMin", this.boundsMin.toDocument()).append("boundsMax", this.boundsMax.toDocument());
        }
        if (this.spectator != null) {
            document.append("spectator", this.spectator.toDocument());
        }
        return document;
    }

    public static @Nullable ArenaConfig fromDocument(Document document) {
        GameMode mode = GameMode.byName(document.getString("mode"));
        if (mode == null) {
            return null;
        }
        ArenaConfig config = new ArenaConfig(document.getString("_id"), mode);
        config.builder = document.get("builder", "Unbekannt");
        if (document.get("boundsMin") instanceof Document min && document.get("boundsMax") instanceof Document max) {
            config.setBounds(BlockPos.fromDocument(min), BlockPos.fromDocument(max));
        }
        if (document.get("spectator") instanceof Document spectator) {
            config.spectator = Position.fromDocument(spectator);
        }
        for (Document spawner : document.getList("globalSpawners", Document.class, List.of())) {
            config.globalSpawners.add(SpawnerData.fromDocument(spawner));
        }
        if (document.get("teams") instanceof Document teams) {
            for (TeamColor color : config.teams.keySet()) {
                if (teams.get(color.name()) instanceof Document team) {
                    config.teams.put(color, TeamConfig.fromDocument(team));
                }
            }
        }
        return config;
    }
}
