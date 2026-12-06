package de.fel1x.teamcrimx.keksturm.arena;

import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.crimxpaper.world.Region;
import de.fel1x.teamcrimx.crimxpaper.world.SlimeMaps;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.game.TeamColor;
import org.bson.Document;
import org.bukkit.Material;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Everything the game needs to know about a map. Stored in the {@code keksturm_arenas} collection;
 * the world itself is a slime world in GridFS ({@link SlimeMaps}).
 */
public final class ArenaConfig {

    private final String name;
    private final Variant variant;
    private String builder = "Unbekannt";
    private @Nullable Region bounds;
    private @Nullable Position spectator;
    /** areas whose gold blocks give cookies */
    private final List<Region> middle = new ArrayList<>();
    /** areas where the cookie rain may start */
    private final List<Region> rain = new ArrayList<>();
    private final Map<TeamColor, TeamConfig> teams = new EnumMap<>(TeamColor.class);

    public ArenaConfig(String name, Variant variant) {
        this.name = name;
        this.variant = variant;
        for (int i = 0; i < variant.getTeams(); i++) {
            this.teams.put(TeamColor.values()[i], new TeamConfig());
        }
    }

    public String getName() {
        return this.name;
    }

    /** @return name of the slime world */
    public String getWorldName() {
        return SlimeMaps.worldName(Keksturm.WORLD_PREFIX, this.name);
    }

    public Variant getVariant() {
        return this.variant;
    }

    public String getBuilder() {
        return this.builder;
    }

    public void setBuilder(String builder) {
        this.builder = builder;
    }

    /** @return the playable area, below it players die */
    public @Nullable Region getBounds() {
        return this.bounds;
    }

    public void setBounds(@Nullable Region bounds) {
        this.bounds = bounds;
    }

    public @Nullable Position getSpectator() {
        return this.spectator;
    }

    public void setSpectator(@Nullable Position spectator) {
        this.spectator = spectator;
    }

    public List<Region> getMiddle() {
        return this.middle;
    }

    public List<Region> getRain() {
        return this.rain;
    }

    public Map<TeamColor, TeamConfig> getTeams() {
        return this.teams;
    }

    /** @return blocks of one tower (all towers are equal once the map is complete) */
    public int getTowerSize() {
        return this.teams.values().stream().mapToInt(team -> team.getTower().size()).max().orElse(0);
    }

    /**
     * @param world the world of the map to check the gold blocks, {@code null} to skip that check
     * @return what is still missing before the map can be played, empty if it is complete
     */
    public List<String> validate(@Nullable World world, Material gold) {
        List<String> missing = new ArrayList<>();
        if (this.bounds == null) {
            missing.add("Spielbereich");
        }
        if (this.spectator == null) {
            missing.add("Spectator-Spawn");
        }
        if (this.middle.isEmpty()) {
            missing.add("Mitte (Bereich mit Goldblöcken)");
        } else if (world != null && !this.hasGold(world, gold)) {
            missing.add("Die Mitte enthält keinen Goldblock");
        }
        if (this.rain.isEmpty()) {
            missing.add("Regenbereich");
        }
        this.teams.forEach((color, team) -> team.getMissing()
                .forEach(entry -> missing.add("Team " + color.getDisplayName() + ": " + entry)));

        long sizes = this.teams.values().stream().map(team -> team.getTower().size()).filter(size -> size > 0).distinct().count();
        if (sizes > 1) {
            missing.add("Alle Türme brauchen gleich viele Blöcke (" + this.teams.entrySet().stream()
                    .map(entry -> entry.getKey().getDisplayName() + " " + entry.getValue().getTower().size())
                    .collect(Collectors.joining(", ")) + ")");
        }
        return missing;
    }

    private boolean hasGold(World world, Material gold) {
        for (Region region : this.middle) {
            for (int x = region.min().x(); x <= region.max().x(); x++) {
                for (int y = region.min().y(); y <= region.max().y(); y++) {
                    for (int z = region.min().z(); z <= region.max().z(); z++) {
                        if (world.getBlockAt(x, y, z).getType() == gold) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public Document toDocument() {
        Document teams = new Document();
        this.teams.forEach((color, team) -> teams.append(color.name(), team.toDocument()));

        Document document = new Document("_id", this.name)
                .append("variant", this.variant.getName())
                .append("builder", this.builder)
                .append("middle", this.middle.stream().map(Region::toDocument).toList())
                .append("rain", this.rain.stream().map(Region::toDocument).toList())
                .append("teams", teams);
        if (this.bounds != null) {
            document.append("bounds", this.bounds.toDocument());
        }
        if (this.spectator != null) {
            document.append("spectator", this.spectator.toDocument());
        }
        return document;
    }

    public static @Nullable ArenaConfig fromDocument(Document document) {
        Variant variant = Variant.byName(document.getString("variant"));
        if (variant == null) {
            return null;
        }
        ArenaConfig config = new ArenaConfig(document.getString("_id"), variant);
        config.builder = document.get("builder", "Unbekannt");
        if (document.get("bounds") instanceof Document bounds) {
            config.bounds = Region.fromDocument(bounds);
        }
        if (document.get("spectator") instanceof Document spectator) {
            config.spectator = Position.fromDocument(spectator);
        }
        for (Document region : document.getList("middle", Document.class, List.of())) {
            config.middle.add(Region.fromDocument(region));
        }
        for (Document region : document.getList("rain", Document.class, List.of())) {
            config.rain.add(Region.fromDocument(region));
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
