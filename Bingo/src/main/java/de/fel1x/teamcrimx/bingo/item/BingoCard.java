package de.fel1x.teamcrimx.bingo.item;

import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * The nine items of a round, laid out as 3x3 grid (index 0 is top left, 8 bottom right).
 * Every team plays the same card.
 */
public final class BingoCard {

    public static final int SIZE = 9;

    /** Items of these families appear at most once per card (no "red wool + blue wool") */
    private static final Set<String> FAMILIES = Set.of("WOOL", "GLASS", "DYE", "BED", "CARPET", "CONCRETE",
            "TERRACOTTA", "BANNER", "PANE", "CANDLE", "SAPLING", "LEAVES", "LOG", "PLANKS", "TULIP");

    private final BingoDifficulty difficulty;
    private final BingoItem[] items = new BingoItem[SIZE];
    private final Map<Material, Integer> indexByMaterial = new EnumMap<>(Material.class);
    private final Random random = new Random();

    public BingoCard(BingoDifficulty difficulty) {
        this.difficulty = difficulty;
        for (int i = 0; i < SIZE; i++) {
            this.items[i] = this.pickItem();
            this.indexByMaterial.put(this.items[i].material(), i);
        }
    }

    public BingoDifficulty getDifficulty() {
        return this.difficulty;
    }

    public BingoItem get(int index) {
        return this.items[index];
    }

    /**
     * @return position of the material on the card or {@code -1}
     */
    public int indexOf(Material material) {
        return this.indexByMaterial.getOrDefault(material, -1);
    }

    /**
     * Replaces an item with a new random one (used by {@code /skipitem} before the round starts).
     */
    public BingoItem reroll(int index) {
        this.indexByMaterial.remove(this.items[index].material());
        this.items[index] = this.pickItem();
        this.indexByMaterial.put(this.items[index].material(), index);
        return this.items[index];
    }

    private BingoItem pickItem() {
        BingoDifficulty itemDifficulty = this.rollItemDifficulty();

        Set<String> usedFamilies = new HashSet<>();
        for (BingoItem item : this.items) {
            if (item != null && family(item.material()) != null) {
                usedFamilies.add(family(item.material()));
            }
        }

        List<BingoItem> candidates = new ArrayList<>();
        for (BingoItem item : ItemPool.items()) {
            String family = family(item.material());
            if (item.difficulty() == itemDifficulty && !this.indexByMaterial.containsKey(item.material())
                    && (family == null || !usedFamilies.contains(family))) {
                candidates.add(item);
            }
        }
        if (candidates.isEmpty()) {
            // should not happen with the item pool, but never fail the round because of it
            for (BingoItem item : ItemPool.items()) {
                if (!this.indexByMaterial.containsKey(item.material())) {
                    candidates.add(item);
                }
            }
        }
        return candidates.get(this.random.nextInt(candidates.size()));
    }

    private BingoDifficulty rollItemDifficulty() {
        int[] weights = this.difficulty.weights();
        int roll = this.random.nextInt(weights[0] + weights[1] + weights[2]);
        if (roll < weights[0]) {
            return BingoDifficulty.EASY;
        }
        return roll < weights[0] + weights[1] ? BingoDifficulty.NORMAL : BingoDifficulty.HARD;
    }

    private static @Nullable String family(Material material) {
        String name = material.name();
        int split = name.lastIndexOf('_');
        String suffix = split >= 0 ? name.substring(split + 1) : name;
        return FAMILIES.contains(suffix) ? suffix : null;
    }
}
