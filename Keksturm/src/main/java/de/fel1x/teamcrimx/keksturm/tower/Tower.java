package de.fel1x.teamcrimx.keksturm.tower;

import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Region;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The tower of a team during the round. Every block has an index (its place in the build order); the
 * apprentice always fills the lowest free index, so holes made by enemies are repaired first.
 */
public final class Tower {

    private final List<BlockPos> blocks;
    private final Map<Long, Integer> indices = new HashMap<>();
    private final BitSet filled = new BitSet();
    private final Region bounds;
    private final Region area;
    private final int pricePerBlock;
    /** paid blocks the apprentice has not built yet */
    private int credit;
    private long lastAttack;

    /**
     * @param cost       cookies of the whole tower
     * @param areaRadius blocks around the tower which belong to the tower area
     */
    public Tower(List<BlockPos> blocks, int cost, int areaRadius) {
        this.blocks = List.copyOf(blocks);
        for (int i = 0; i < this.blocks.size(); i++) {
            this.indices.put(this.blocks.get(i).key(), i);
        }
        BlockPos first = this.blocks.getFirst();
        int minX = first.x(), minY = first.y(), minZ = first.z(), maxX = minX, maxY = minY, maxZ = minZ;
        for (BlockPos pos : this.blocks) {
            minX = Math.min(minX, pos.x());
            minY = Math.min(minY, pos.y());
            minZ = Math.min(minZ, pos.z());
            maxX = Math.max(maxX, pos.x());
            maxY = Math.max(maxY, pos.y());
            maxZ = Math.max(maxZ, pos.z());
        }
        this.bounds = new Region(new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ));
        this.area = this.bounds.expand(areaRadius);
        this.pricePerBlock = Math.max(1, Math.round(cost / (float) this.blocks.size()));
    }

    public int size() {
        return this.blocks.size();
    }

    public int getFilled() {
        return this.filled.cardinality();
    }

    public int getMissing() {
        return this.size() - this.getFilled();
    }

    /** @return the filled share in percent; 100 only when every block is set */
    public int getPercent() {
        int filled = this.getFilled();
        if (filled >= this.size()) {
            return 100;
        }
        return Math.min(99, filled * 100 / this.size());
    }

    public boolean isComplete() {
        return this.getFilled() >= this.size();
    }

    /** @return index of the block or -1 if it is not part of the tower */
    public int indexOf(int x, int y, int z) {
        return this.indices.getOrDefault(BlockPos.key(x, y, z), -1);
    }

    public BlockPos getBlock(int index) {
        return this.blocks.get(index);
    }

    public boolean isFilled(int index) {
        return this.filled.get(index);
    }

    /** @return the next block to build, -1 if the tower is complete */
    public int nextMissing() {
        int index = this.filled.nextClearBit(0);
        return index < this.size() ? index : -1;
    }

    public void fill(int index) {
        this.filled.set(index);
    }

    /** @return {@code true} if the block was filled before */
    public boolean clear(int index) {
        boolean was = this.filled.get(index);
        this.filled.clear(index);
        return was;
    }

    public int getPricePerBlock() {
        return this.pricePerBlock;
    }

    public int getCredit() {
        return this.credit;
    }

    public void addCredit(int blocks) {
        this.credit += blocks;
    }

    public void consumeCredit() {
        this.credit = Math.max(0, this.credit - 1);
    }

    /** @return blocks that can still be paid: missing blocks without the paid ones */
    public int getPayable() {
        return Math.max(0, this.getMissing() - this.credit);
    }

    /** @return the box around all tower blocks */
    public Region getBounds() {
        return this.bounds;
    }

    /** @return the tower and the blocks around it (guard, resistance) */
    public Region getArea() {
        return this.area;
    }

    /** @return the place on top of the tower for the tower teleport */
    public Location getTop(World world) {
        Location center = this.bounds.center(world);
        center.setY(this.bounds.max().y() + 1);
        return center;
    }

    public long getLastAttack() {
        return this.lastAttack;
    }

    public void setLastAttack(long lastAttack) {
        this.lastAttack = lastAttack;
    }
}
