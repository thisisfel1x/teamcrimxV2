package de.fel1x.teamcrimx.keksturm.machine;

import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Region;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.TextDisplay;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A machine on the map. It builds itself block by block first and produces afterwards.
 */
public final class PlacedMachine {

    /** One block of the machine still to be placed */
    public record PendingBlock(BlockPos pos, BlockData data) {
    }

    private final MachineType type;
    private final KtTeam team;
    private final Region bounds;
    private final List<PendingBlock> blocks;
    private final int blocksPerTick;
    private final @Nullable TextDisplay label;
    private int placed;
    private long nextDrop;

    public PlacedMachine(MachineType type, KtTeam team, Region bounds, List<PendingBlock> blocks, int buildTicks,
                         @Nullable TextDisplay label) {
        this.type = type;
        this.team = team;
        this.bounds = bounds;
        this.blocks = blocks;
        this.blocksPerTick = Math.max(1, (int) Math.ceil(blocks.size() / (double) Math.max(1, buildTicks)));
        this.label = label;
    }

    public MachineType getType() {
        return this.type;
    }

    public KtTeam getTeam() {
        return this.team;
    }

    public Region getBounds() {
        return this.bounds;
    }

    public boolean isBuilt() {
        return this.placed >= this.blocks.size();
    }

    /**
     * Places the next blocks of the machine.
     *
     * @return {@code true} once the machine is complete
     */
    public boolean build(World world) {
        int end = Math.min(this.blocks.size(), this.placed + this.blocksPerTick);
        for (int i = this.placed; i < end; i++) {
            PendingBlock block = this.blocks.get(i);
            block.pos().toBlock(world).setBlockData(block.data(), false);
        }
        this.placed = end;
        return this.isBuilt();
    }

    /** @return the build progress in percent */
    public int getBuildPercent() {
        return this.blocks.isEmpty() ? 100 : this.placed * 100 / this.blocks.size();
    }

    public long getNextDrop() {
        return this.nextDrop;
    }

    public void setNextDrop(long nextDrop) {
        this.nextDrop = nextDrop;
    }

    /** @return where the products appear: above the middle of the machine */
    public Location getDropLocation(World world) {
        Location center = this.bounds.center(world);
        center.setY(this.bounds.max().y() + 1.2);
        return center;
    }

    public @Nullable TextDisplay getLabel() {
        return this.label;
    }

    public boolean isNear(Location location, int radius) {
        return this.bounds.expand(radius).contains(location);
    }
}
