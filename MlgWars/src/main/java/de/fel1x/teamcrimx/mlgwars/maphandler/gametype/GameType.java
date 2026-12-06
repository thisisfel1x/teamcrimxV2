package de.fel1x.teamcrimx.mlgwars.maphandler.gametype;

import de.fel1x.teamcrimx.crimxpaper.utils.Cuboid;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.maphandler.ChestFiller;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Rules of a round. The default implementation is the classic game; special modes override
 * the loot and hook into the game loop.
 */
public abstract class GameType {

    public final MlgWarsMatch match;
    public final Random random = new Random();

    private int itemMultiplier = 1;

    public GameType(MlgWarsMatch match) {
        this.match = match;
    }

    public abstract String getGameTypeName();

    public ArrayList<ItemStack> getTierOneItems() {
        return ChestFiller.getTier1Items();
    }

    public ArrayList<ItemStack> getTierTwoItems() {
        return ChestFiller.getTier2Items();
    }

    /**
     * Called once when the round starts, after the kits were handed out.
     */
    public void gameInit() {
        if (this.itemMultiplier <= 1) {
            return;
        }
        for (Player player : this.match.getData().getPlayers()) {
            for (ItemStack item : player.getInventory().getContents()) {
                if (item != null) {
                    item.setAmount(Math.min(item.getAmount() * this.itemMultiplier, 99));
                }
            }
        }
    }

    /** Called every second while the protection time is over. */
    public void gameTick() {
    }

    public void kill(Player killer, Player deadPlayer) {
    }

    public void death(Player player) {
    }

    public void quit(Player player) {
        this.death(player);
    }

    public void finish() {
    }

    /** Called when the mode is replaced or the match closes - listeners and tasks of the mode end here */
    public void close() {
    }

    public void setItemMultiplier(int itemMultiplier) {
        this.itemMultiplier = itemMultiplier;
    }

    /**
     * Fills all chests of the map: tier one loot everywhere, tier two loot in the middle.
     */
    public void fillChests() {
        Cuboid map = this.match.getData().getMapRegion();
        Cuboid middle = this.match.getData().getMiddleRegion();
        if (map == null || middle == null) {
            return;
        }
        this.fill(map, this.getTierOneItems(), 8, false);
        this.fill(middle, this.getTierTwoItems(), 10, true);
    }

    private void fill(Cuboid region, List<ItemStack> loot, int minItems, boolean allChestTypes) {
        if (loot.isEmpty()) {
            return;
        }
        List<ItemStack> pool = new ArrayList<>(loot);

        for (Chunk chunk : region.getChunks()) {
            for (BlockState state : chunk.getTileEntities()) {
                if (!(state instanceof Chest chest) || (!allChestTypes && state.getType() != Material.CHEST)) {
                    continue;
                }

                Inventory inventory = chest.getBlockInventory();
                inventory.clear();
                Collections.shuffle(pool, this.random);

                // every material at most once per chest, each item in its own random slot
                List<Integer> slots = new ArrayList<>();
                for (int slot = 0; slot < inventory.getSize(); slot++) {
                    slots.add(slot);
                }
                Collections.shuffle(slots, this.random);

                int amount = Math.min(minItems + this.random.nextInt(7), slots.size());
                Set<Material> used = EnumSet.noneOf(Material.class);
                int placed = 0;
                for (ItemStack item : pool) {
                    if (placed >= amount) {
                        break;
                    }
                    if (used.add(item.getType())) {
                        inventory.setItem(slots.get(placed++), item);
                    }
                }
            }
        }
    }
}
