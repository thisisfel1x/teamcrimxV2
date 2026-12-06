package de.fel1x.teamcrimx.crimxpaper.world;

import org.bson.Document;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * A box of blocks without world, both corners included. Used for map areas set up with two corners.
 */
public record Region(BlockPos min, BlockPos max) {

    public Region {
        BlockPos low = new BlockPos(Math.min(min.x(), max.x()), Math.min(min.y(), max.y()), Math.min(min.z(), max.z()));
        BlockPos high = new BlockPos(Math.max(min.x(), max.x()), Math.max(min.y(), max.y()), Math.max(min.z(), max.z()));
        min = low;
        max = high;
    }

    /** @return the region between two opposite corners */
    public static Region of(BlockPos first, BlockPos second) {
        return new Region(first, second);
    }

    public boolean contains(int x, int y, int z) {
        return x >= this.min.x() && x <= this.max.x()
                && y >= this.min.y() && y <= this.max.y()
                && z >= this.min.z() && z <= this.max.z();
    }

    public boolean contains(BlockPos pos) {
        return this.contains(pos.x(), pos.y(), pos.z());
    }

    public boolean contains(Location location) {
        return this.contains(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    /** @return {@code true} if the column x/z lies inside, ignoring the height */
    public boolean containsColumn(int x, int z) {
        return x >= this.min.x() && x <= this.max.x() && z >= this.min.z() && z <= this.max.z();
    }

    public int sizeX() {
        return this.max.x() - this.min.x() + 1;
    }

    public int sizeY() {
        return this.max.y() - this.min.y() + 1;
    }

    public int sizeZ() {
        return this.max.z() - this.min.z() + 1;
    }

    public long volume() {
        return (long) this.sizeX() * this.sizeY() * this.sizeZ();
    }

    /** @return the region grown by {@code amount} blocks in every direction */
    public Region expand(int amount) {
        return new Region(new BlockPos(this.min.x() - amount, this.min.y() - amount, this.min.z() - amount),
                new BlockPos(this.max.x() + amount, this.max.y() + amount, this.max.z() + amount));
    }

    /** @return the center of the region (middle of the blocks) */
    public Location center(World world) {
        return new Location(world, (this.min.x() + this.max.x() + 1) / 2.0, (this.min.y() + this.max.y() + 1) / 2.0,
                (this.min.z() + this.max.z() + 1) / 2.0);
    }

    /** @return {@code true} if both regions share at least one block */
    public boolean intersects(Region other) {
        return this.min.x() <= other.max.x() && this.max.x() >= other.min.x()
                && this.min.y() <= other.max.y() && this.max.y() >= other.min.y()
                && this.min.z() <= other.max.z() && this.max.z() >= other.min.z();
    }

    public Document toDocument() {
        return new Document("min", this.min.toDocument()).append("max", this.max.toDocument());
    }

    public static Region fromDocument(Document document) {
        return new Region(BlockPos.fromDocument(document.get("min", Document.class)),
                BlockPos.fromDocument(document.get("max", Document.class)));
    }
}
