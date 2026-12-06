package de.fel1x.teamcrimx.crimxpaper.world;

import org.bson.Document;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

/**
 * A block position without world (the world is the map world at runtime).
 */
public record BlockPos(int x, int y, int z) {

    public static BlockPos of(Block block) {
        return new BlockPos(block.getX(), block.getY(), block.getZ());
    }

    public static BlockPos of(Location location) {
        return new BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    public Block toBlock(World world) {
        return world.getBlockAt(this.x, this.y, this.z);
    }

    /** Packed into one long - used for the fast lookup of player placed blocks */
    public long key() {
        return key(this.x, this.y, this.z);
    }

    public static long key(int x, int y, int z) {
        return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | ((long) y & 0xFFF);
    }

    public double distanceSquared(Location location) {
        double dx = this.x + 0.5 - location.getX();
        double dy = this.y - location.getY();
        double dz = this.z + 0.5 - location.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    public Document toDocument() {
        return new Document("x", this.x).append("y", this.y).append("z", this.z);
    }

    public static BlockPos fromDocument(Document document) {
        return new BlockPos(document.getInteger("x"), document.getInteger("y"), document.getInteger("z"));
    }
}
