package de.fel1x.teamcrimx.bedwars.arena;

import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import org.bson.Document;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything of one team is on the map. Filled step by step during the setup.
 */
public final class TeamConfig {

    private @Nullable Position spawn;
    private @Nullable Position shop;
    private @Nullable BlockPos bedHead;
    private @Nullable BlockPos bedFoot;
    private final List<SpawnerData> spawners = new ArrayList<>();

    public @Nullable Position getSpawn() {
        return this.spawn;
    }

    public void setSpawn(Position spawn) {
        this.spawn = spawn;
    }

    public @Nullable Position getShop() {
        return this.shop;
    }

    public void setShop(Position shop) {
        this.shop = shop;
    }

    public @Nullable BlockPos getBedHead() {
        return this.bedHead;
    }

    public @Nullable BlockPos getBedFoot() {
        return this.bedFoot;
    }

    public void setBed(BlockPos head, BlockPos foot) {
        this.bedHead = head;
        this.bedFoot = foot;
    }

    public List<SpawnerData> getSpawners() {
        return this.spawners;
    }

    /**
     * @return what is still missing, empty if the team is complete
     */
    public List<String> getMissing() {
        List<String> missing = new ArrayList<>();
        if (this.spawn == null) {
            missing.add("Spawn");
        }
        if (this.bedHead == null || this.bedFoot == null) {
            missing.add("Bett");
        }
        if (this.shop == null) {
            missing.add("Shop");
        }
        if (this.spawners.isEmpty()) {
            missing.add("Spawner");
        }
        return missing;
    }

    public Document toDocument() {
        Document document = new Document();
        if (this.spawn != null) {
            document.append("spawn", this.spawn.toDocument());
        }
        if (this.shop != null) {
            document.append("shop", this.shop.toDocument());
        }
        if (this.bedHead != null && this.bedFoot != null) {
            document.append("bedHead", this.bedHead.toDocument()).append("bedFoot", this.bedFoot.toDocument());
        }
        document.append("spawners", this.spawners.stream().map(SpawnerData::toDocument).toList());
        return document;
    }

    public static TeamConfig fromDocument(Document document) {
        TeamConfig config = new TeamConfig();
        if (document.get("spawn") instanceof Document spawn) {
            config.spawn = Position.fromDocument(spawn);
        }
        if (document.get("shop") instanceof Document shop) {
            config.shop = Position.fromDocument(shop);
        }
        if (document.get("bedHead") instanceof Document head && document.get("bedFoot") instanceof Document foot) {
            config.setBed(BlockPos.fromDocument(head), BlockPos.fromDocument(foot));
        }
        for (Document spawner : document.getList("spawners", Document.class, List.of())) {
            config.spawners.add(SpawnerData.fromDocument(spawner));
        }
        return config;
    }
}
