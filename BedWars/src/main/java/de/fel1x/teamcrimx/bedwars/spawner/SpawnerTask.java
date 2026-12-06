package de.fel1x.teamcrimx.bedwars.spawner;

import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTasks;
import de.fel1x.teamcrimx.bedwars.arena.ResourceType;
import de.fel1x.teamcrimx.bedwars.arena.SpawnerData;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.bedwars.shop.Currency;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * Drops the currencies on all spawners of the map.
 * <p>
 * Items fall straight down (no velocity) so they stay on narrow islands. Instead of a new entity
 * per drop, the amount of an item already lying on the spawner is raised, and a spawner stops once
 * {@link ResourceType#getCap()} items are lying on it - unvisited islands produce no entity lag.
 */
public final class SpawnerTask {

    private static final double MERGE_RADIUS = 1.5;
    private static final Vector NO_VELOCITY = new Vector(0, 0, 0);

    private final List<Location> bronze = new ArrayList<>();
    private final List<Location> iron = new ArrayList<>();
    private final List<Location> gold = new ArrayList<>();
    private BukkitTask task;
    private long tick;

    public SpawnerTask(BedWarsGame game) {
        World world = game.getWorld();
        List<SpawnerData> spawners = new ArrayList<>(game.getArena().getGlobalSpawners());
        for (BedWarsTeam team : game.getTeams()) {
            spawners.addAll(team.getConfig().getSpawners());
        }
        for (SpawnerData spawner : spawners) {
            Location location = spawner.position().toLocation(world);
            switch (spawner.type()) {
                case BRONZE -> this.bronze.add(location);
                case IRON -> this.iron.add(location);
                case GOLD -> this.gold.add(location);
            }
        }
    }

    /** Runs on the tasks of the match, so it stops with the match at the latest */
    public void start(MatchTasks tasks) {
        this.task = tasks.timer(this::tick, 1L, 1L);
    }

    public void stop() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
    }

    private void tick() {
        this.tick++;
        this.spawnAll(ResourceType.BRONZE, this.bronze);
        this.spawnAll(ResourceType.IRON, this.iron);
        this.spawnAll(ResourceType.GOLD, this.gold);
    }

    private void spawnAll(ResourceType type, List<Location> locations) {
        if (this.tick % type.getIntervalTicks() != 0) {
            return;
        }
        for (Location location : locations) {
            this.spawn(type, location);
        }
    }

    private void spawn(ResourceType type, Location location) {
        World world = location.getWorld();
        if (!world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            return;
        }

        int lying = 0;
        Item stack = null;
        for (Item item : world.getNearbyEntitiesByType(Item.class, location, MERGE_RADIUS)) {
            if (Currency.typeOf(item.getItemStack()) != type) {
                continue;
            }
            lying += item.getItemStack().getAmount();
            if (stack == null && item.getItemStack().getAmount() < item.getItemStack().getMaxStackSize()) {
                stack = item;
            }
        }
        if (lying >= type.getCap()) {
            return;
        }

        if (stack != null) {
            var itemStack = stack.getItemStack();
            itemStack.setAmount(itemStack.getAmount() + 1);
            stack.setItemStack(itemStack);
            return;
        }
        world.dropItem(location, Currency.create(type), item -> {
            item.setVelocity(NO_VELOCITY);
            item.setPickupDelay(0);
        });
    }
}
