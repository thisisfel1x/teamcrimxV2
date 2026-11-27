package de.fel1x.teamcrimx.bingo.item;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;

/**
 * Every item that can appear on a bingo card, sorted by topic.
 */
public final class ItemPool {

    private static final List<BingoItem> ITEMS = create();

    private ItemPool() {
    }

    public static List<BingoItem> items() {
        return ITEMS;
    }

    private static List<BingoItem> create() {
        List<BingoItem> items = new ArrayList<>();

        // FOOD
        add(items, Material.APPLE, BingoDifficulty.EASY);
        add(items, Material.MUSHROOM_STEW, BingoDifficulty.EASY);
        add(items, Material.BREAD, BingoDifficulty.EASY);
        add(items, Material.PORKCHOP, BingoDifficulty.EASY);
        add(items, Material.COOKED_PORKCHOP, BingoDifficulty.EASY);
        add(items, Material.GOLDEN_APPLE, BingoDifficulty.NORMAL);
        add(items, Material.ENCHANTED_GOLDEN_APPLE, BingoDifficulty.HARD);
        add(items, Material.CAKE, BingoDifficulty.NORMAL);
        add(items, Material.SWEET_BERRIES, BingoDifficulty.EASY);
        add(items, Material.DRIED_KELP, BingoDifficulty.EASY);
        add(items, Material.SHEARS, BingoDifficulty.EASY);
        add(items, Material.PUMPKIN_PIE, BingoDifficulty.NORMAL);
        add(items, Material.COOKIE, BingoDifficulty.HARD);
        add(items, Material.CARROT, BingoDifficulty.NORMAL);
        add(items, Material.COOKED_MUTTON, BingoDifficulty.EASY);
        add(items, Material.MUTTON, BingoDifficulty.EASY);
        add(items, Material.RABBIT, BingoDifficulty.NORMAL);
        add(items, Material.COOKED_RABBIT, BingoDifficulty.NORMAL);
        add(items, Material.COD, BingoDifficulty.NORMAL);
        add(items, Material.SALMON, BingoDifficulty.NORMAL);
        add(items, Material.NAME_TAG, BingoDifficulty.HARD);

        // TOOLS & WEAPONS
        add(items, Material.DIAMOND_PICKAXE, BingoDifficulty.NORMAL);
        add(items, Material.DIAMOND_AXE, BingoDifficulty.NORMAL);
        add(items, Material.CLOCK, BingoDifficulty.NORMAL);
        add(items, Material.IRON_SHOVEL, BingoDifficulty.EASY);
        add(items, Material.FLINT_AND_STEEL, BingoDifficulty.EASY);
        add(items, Material.COMPASS, BingoDifficulty.NORMAL);
        add(items, Material.BOW, BingoDifficulty.EASY);
        add(items, Material.LEATHER_CHESTPLATE, BingoDifficulty.EASY);
        add(items, Material.DIAMOND_CHESTPLATE, BingoDifficulty.HARD);
        add(items, Material.GOLDEN_LEGGINGS, BingoDifficulty.EASY);
        add(items, Material.LEATHER_BOOTS, BingoDifficulty.EASY);
        add(items, Material.LEATHER_LEGGINGS, BingoDifficulty.EASY);
        add(items, Material.LEATHER_HELMET, BingoDifficulty.EASY);
        add(items, Material.DIAMOND_SWORD, BingoDifficulty.EASY);

        // TRANSPORTATION
        add(items, Material.POWERED_RAIL, BingoDifficulty.NORMAL);
        add(items, Material.DETECTOR_RAIL, BingoDifficulty.NORMAL);
        add(items, Material.RAIL, BingoDifficulty.EASY);
        add(items, Material.MINECART, BingoDifficulty.EASY);
        add(items, Material.CHEST_MINECART, BingoDifficulty.EASY);
        add(items, Material.CARROT_ON_A_STICK, BingoDifficulty.EASY);
        add(items, Material.OAK_BOAT, BingoDifficulty.EASY);
        add(items, Material.BIRCH_BOAT, BingoDifficulty.EASY);
        add(items, Material.JUNGLE_BOAT, BingoDifficulty.HARD);
        add(items, Material.ACACIA_BOAT, BingoDifficulty.HARD);
        add(items, Material.DARK_OAK_BOAT, BingoDifficulty.NORMAL);

        // REDSTONE
        add(items, Material.NOTE_BLOCK, BingoDifficulty.EASY);
        add(items, Material.PISTON, BingoDifficulty.EASY);
        add(items, Material.STICKY_PISTON, BingoDifficulty.HARD);
        add(items, Material.TNT, BingoDifficulty.EASY);
        add(items, Material.TRIPWIRE_HOOK, BingoDifficulty.EASY);
        add(items, Material.OAK_PRESSURE_PLATE, BingoDifficulty.EASY);
        add(items, Material.BIRCH_PRESSURE_PLATE, BingoDifficulty.EASY);
        add(items, Material.REDSTONE_LAMP, BingoDifficulty.NORMAL);
        add(items, Material.SPRUCE_FENCE_GATE, BingoDifficulty.NORMAL);
        add(items, Material.REDSTONE_TORCH, BingoDifficulty.EASY);
        add(items, Material.OAK_TRAPDOOR, BingoDifficulty.EASY);
        add(items, Material.BIRCH_TRAPDOOR, BingoDifficulty.EASY);
        add(items, Material.JUNGLE_TRAPDOOR, BingoDifficulty.HARD);

        // DECORATION
        add(items, Material.CHEST, BingoDifficulty.EASY);
        add(items, Material.IRON_DOOR, BingoDifficulty.EASY);
        add(items, Material.TRAPPED_CHEST, BingoDifficulty.EASY);
        add(items, Material.CRAFTING_TABLE, BingoDifficulty.EASY);
        add(items, Material.FURNACE, BingoDifficulty.EASY);
        add(items, Material.LADDER, BingoDifficulty.EASY);
        add(items, Material.CACTUS, BingoDifficulty.EASY);
        add(items, Material.JUKEBOX, BingoDifficulty.EASY);
        add(items, Material.GLASS, BingoDifficulty.EASY);
        add(items, Material.GLASS_PANE, BingoDifficulty.EASY);
        add(items, Material.POPPY, BingoDifficulty.EASY);
        add(items, Material.DANDELION, BingoDifficulty.EASY);
        add(items, Material.RED_TULIP, BingoDifficulty.EASY);
        add(items, Material.BLUE_ORCHID, BingoDifficulty.EASY);
        add(items, Material.AZURE_BLUET, BingoDifficulty.EASY);
        add(items, Material.ORANGE_TULIP, BingoDifficulty.EASY);
        add(items, Material.WHITE_TULIP, BingoDifficulty.EASY);
        add(items, Material.PINK_TULIP, BingoDifficulty.EASY);
        add(items, Material.ALLIUM, BingoDifficulty.NORMAL);
        add(items, Material.ENCHANTING_TABLE, BingoDifficulty.NORMAL);
        add(items, Material.LILY_PAD, BingoDifficulty.NORMAL);
        add(items, Material.ANVIL, BingoDifficulty.NORMAL);
        add(items, Material.BROWN_MUSHROOM, BingoDifficulty.NORMAL);
        add(items, Material.RED_MUSHROOM, BingoDifficulty.NORMAL);
        add(items, Material.OAK_SIGN, BingoDifficulty.EASY);
        add(items, Material.BIRCH_SIGN, BingoDifficulty.EASY);
        add(items, Material.WHITE_BED, BingoDifficulty.EASY);
        add(items, Material.RED_BED, BingoDifficulty.EASY);
        add(items, Material.YELLOW_BED, BingoDifficulty.NORMAL);
        add(items, Material.GREEN_BED, BingoDifficulty.NORMAL);
        add(items, Material.BLUE_BED, BingoDifficulty.NORMAL);
        add(items, Material.PURPLE_BED, BingoDifficulty.NORMAL);
        add(items, Material.ITEM_FRAME, BingoDifficulty.EASY);
        add(items, Material.FLOWER_POT, BingoDifficulty.EASY);
        add(items, Material.ARMOR_STAND, BingoDifficulty.EASY);
        add(items, Material.CAMPFIRE, BingoDifficulty.EASY);
        add(items, Material.BLAST_FURNACE, BingoDifficulty.EASY);
        add(items, Material.LOOM, BingoDifficulty.EASY);
        add(items, Material.FLETCHING_TABLE, BingoDifficulty.EASY);
        add(items, Material.STONECUTTER, BingoDifficulty.EASY);
        add(items, Material.LANTERN, BingoDifficulty.EASY);
        add(items, Material.PAINTING, BingoDifficulty.EASY);
        add(items, Material.ROSE_BUSH, BingoDifficulty.EASY);
        add(items, Material.PEONY, BingoDifficulty.EASY);
        add(items, Material.LILAC, BingoDifficulty.EASY);
        add(items, Material.SCAFFOLDING, BingoDifficulty.HARD);
        add(items, Material.COAL, BingoDifficulty.EASY);
        add(items, Material.CHARCOAL, BingoDifficulty.EASY);
        add(items, Material.DIAMOND, BingoDifficulty.EASY);
        add(items, Material.IRON_INGOT, BingoDifficulty.EASY);
        add(items, Material.GOLD_INGOT, BingoDifficulty.EASY);
        add(items, Material.STICK, BingoDifficulty.EASY);
        add(items, Material.BRICK, BingoDifficulty.EASY);
        add(items, Material.SNOWBALL, BingoDifficulty.EASY);
        add(items, Material.WHEAT_SEEDS, BingoDifficulty.EASY);
        add(items, Material.WHEAT, BingoDifficulty.EASY);
        add(items, Material.FLINT, BingoDifficulty.EASY);
        add(items, Material.SUGAR_CANE, BingoDifficulty.EASY);
        add(items, Material.CLAY_BALL, BingoDifficulty.EASY);
        add(items, Material.PAPER, BingoDifficulty.EASY);
        add(items, Material.BOOK, BingoDifficulty.EASY);
        add(items, Material.BOOKSHELF, BingoDifficulty.EASY);
        add(items, Material.EGG, BingoDifficulty.EASY);

        // SOME RANDOM BLOCKS
        add(items, Material.STONE, BingoDifficulty.EASY);
        add(items, Material.WATER_BUCKET, BingoDifficulty.EASY);
        add(items, Material.LAVA_BUCKET, BingoDifficulty.EASY);
        add(items, Material.MILK_BUCKET, BingoDifficulty.EASY);
        add(items, Material.COMPOSTER, BingoDifficulty.EASY);
        add(items, Material.SAND, BingoDifficulty.EASY);
        add(items, Material.SANDSTONE, BingoDifficulty.EASY);
        add(items, Material.SANDSTONE_SLAB, BingoDifficulty.EASY);
        add(items, Material.SANDSTONE_STAIRS, BingoDifficulty.EASY);
        add(items, Material.SANDSTONE_WALL, BingoDifficulty.EASY);
        add(items, Material.IRON_BLOCK, BingoDifficulty.EASY);
        add(items, Material.GOLD_BLOCK, BingoDifficulty.NORMAL);
        add(items, Material.LAPIS_BLOCK, BingoDifficulty.NORMAL);
        add(items, Material.COBBLESTONE, BingoDifficulty.EASY);
        add(items, Material.COBBLESTONE_WALL, BingoDifficulty.EASY);
        add(items, Material.COBBLESTONE_STAIRS, BingoDifficulty.EASY);
        add(items, Material.COBBLESTONE_SLAB, BingoDifficulty.EASY);
        add(items, Material.DIRT, BingoDifficulty.EASY);
        add(items, Material.GRANITE, BingoDifficulty.EASY);
        add(items, Material.POLISHED_GRANITE, BingoDifficulty.EASY);
        add(items, Material.ANDESITE, BingoDifficulty.EASY);
        add(items, Material.POLISHED_ANDESITE, BingoDifficulty.EASY);
        add(items, Material.ACACIA_LOG, BingoDifficulty.HARD);
        add(items, Material.BIRCH_LOG, BingoDifficulty.EASY);
        add(items, Material.DARK_OAK_LOG, BingoDifficulty.EASY);
        add(items, Material.JUNGLE_LOG, BingoDifficulty.HARD);
        add(items, Material.OAK_LOG, BingoDifficulty.EASY);
        add(items, Material.ACACIA_PLANKS, BingoDifficulty.HARD);
        add(items, Material.BIRCH_PLANKS, BingoDifficulty.EASY);
        add(items, Material.DARK_OAK_PLANKS, BingoDifficulty.EASY);
        add(items, Material.JUNGLE_PLANKS, BingoDifficulty.HARD);
        add(items, Material.OAK_PLANKS, BingoDifficulty.EASY);
        add(items, Material.ACACIA_SLAB, BingoDifficulty.HARD);
        add(items, Material.BIRCH_SLAB, BingoDifficulty.EASY);
        add(items, Material.DARK_OAK_SLAB, BingoDifficulty.EASY);
        add(items, Material.JUNGLE_SLAB, BingoDifficulty.HARD);
        add(items, Material.OAK_SLAB, BingoDifficulty.NORMAL);
        add(items, Material.ACACIA_STAIRS, BingoDifficulty.HARD);
        add(items, Material.BIRCH_STAIRS, BingoDifficulty.EASY);
        add(items, Material.DARK_OAK_STAIRS, BingoDifficulty.EASY);
        add(items, Material.JUNGLE_STAIRS, BingoDifficulty.HARD);
        add(items, Material.ACACIA_FENCE, BingoDifficulty.HARD);
        add(items, Material.BIRCH_FENCE, BingoDifficulty.EASY);
        add(items, Material.DARK_OAK_FENCE, BingoDifficulty.EASY);
        add(items, Material.JUNGLE_FENCE, BingoDifficulty.HARD);
        add(items, Material.OAK_FENCE, BingoDifficulty.EASY);
        add(items, Material.ACACIA_FENCE_GATE, BingoDifficulty.HARD);
        add(items, Material.BIRCH_FENCE_GATE, BingoDifficulty.EASY);
        add(items, Material.DARK_OAK_FENCE_GATE, BingoDifficulty.EASY);
        add(items, Material.JUNGLE_FENCE_GATE, BingoDifficulty.HARD);
        add(items, Material.OAK_FENCE_GATE, BingoDifficulty.EASY);
        add(items, Material.JACK_O_LANTERN, BingoDifficulty.NORMAL);
        add(items, Material.PUMPKIN, BingoDifficulty.NORMAL);
        add(items, Material.CARVED_PUMPKIN, BingoDifficulty.NORMAL);
        add(items, Material.NETHERRACK, BingoDifficulty.NORMAL);
        add(items, Material.OBSIDIAN, BingoDifficulty.NORMAL);
        add(items, Material.STONE_BRICKS, BingoDifficulty.NORMAL);
        add(items, Material.OAK_SAPLING, BingoDifficulty.EASY);
        add(items, Material.SPRUCE_SAPLING, BingoDifficulty.EASY);
        add(items, Material.BIRCH_SAPLING, BingoDifficulty.EASY);
        add(items, Material.JUNGLE_SAPLING, BingoDifficulty.HARD);
        add(items, Material.ACACIA_SAPLING, BingoDifficulty.HARD);
        add(items, Material.DARK_OAK_SAPLING, BingoDifficulty.NORMAL);
        add(items, Material.OAK_LEAVES, BingoDifficulty.EASY);
        add(items, Material.SPRUCE_LEAVES, BingoDifficulty.EASY);
        add(items, Material.BIRCH_LEAVES, BingoDifficulty.EASY);
        add(items, Material.JUNGLE_LEAVES, BingoDifficulty.HARD);
        add(items, Material.ACACIA_LEAVES, BingoDifficulty.HARD);
        add(items, Material.DARK_OAK_LEAVES, BingoDifficulty.NORMAL);

        // COLOR
        add(items, Material.WHITE_WOOL, BingoDifficulty.EASY);
        add(items, Material.ORANGE_WOOL, BingoDifficulty.EASY);
        add(items, Material.PINK_WOOL, BingoDifficulty.EASY);
        add(items, Material.LIGHT_BLUE_WOOL, BingoDifficulty.EASY);
        add(items, Material.YELLOW_WOOL, BingoDifficulty.EASY);
        add(items, Material.LIGHT_GRAY_WOOL, BingoDifficulty.EASY);
        add(items, Material.GRAY_WOOL, BingoDifficulty.EASY);
        add(items, Material.CYAN_WOOL, BingoDifficulty.EASY);
        add(items, Material.PURPLE_WOOL, BingoDifficulty.EASY);
        add(items, Material.BLUE_WOOL, BingoDifficulty.EASY);
        add(items, Material.BROWN_WOOL, BingoDifficulty.EASY);
        add(items, Material.GREEN_WOOL, BingoDifficulty.EASY);
        add(items, Material.RED_WOOL, BingoDifficulty.EASY);
        add(items, Material.BLACK_WOOL, BingoDifficulty.EASY);
        add(items, Material.WHITE_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.ORANGE_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.PINK_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.LIGHT_BLUE_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.YELLOW_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.LIGHT_GRAY_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.GRAY_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.CYAN_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.PURPLE_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.BLUE_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.BROWN_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.GREEN_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.RED_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.BLACK_STAINED_GLASS, BingoDifficulty.EASY);
        add(items, Material.WHITE_CARPET, BingoDifficulty.EASY);
        add(items, Material.ORANGE_CARPET, BingoDifficulty.EASY);
        add(items, Material.PINK_CARPET, BingoDifficulty.EASY);
        add(items, Material.LIGHT_BLUE_CARPET, BingoDifficulty.EASY);
        add(items, Material.YELLOW_CARPET, BingoDifficulty.EASY);
        add(items, Material.LIGHT_GRAY_CARPET, BingoDifficulty.EASY);
        add(items, Material.GRAY_CARPET, BingoDifficulty.EASY);
        add(items, Material.CYAN_CARPET, BingoDifficulty.EASY);
        add(items, Material.PURPLE_CARPET, BingoDifficulty.EASY);
        add(items, Material.BLUE_CARPET, BingoDifficulty.EASY);
        add(items, Material.BROWN_CARPET, BingoDifficulty.EASY);
        add(items, Material.GREEN_CARPET, BingoDifficulty.EASY);
        add(items, Material.RED_CARPET, BingoDifficulty.EASY);
        add(items, Material.BLACK_CARPET, BingoDifficulty.EASY);
        add(items, Material.WHITE_DYE, BingoDifficulty.EASY);
        add(items, Material.ORANGE_DYE, BingoDifficulty.EASY);
        add(items, Material.PINK_DYE, BingoDifficulty.EASY);
        add(items, Material.LIGHT_BLUE_DYE, BingoDifficulty.EASY);
        add(items, Material.YELLOW_DYE, BingoDifficulty.EASY);
        add(items, Material.LIGHT_GRAY_DYE, BingoDifficulty.EASY);
        add(items, Material.GRAY_DYE, BingoDifficulty.EASY);
        add(items, Material.CYAN_DYE, BingoDifficulty.EASY);
        add(items, Material.PURPLE_DYE, BingoDifficulty.EASY);
        add(items, Material.BLUE_DYE, BingoDifficulty.EASY);
        add(items, Material.BROWN_DYE, BingoDifficulty.EASY);
        add(items, Material.GREEN_DYE, BingoDifficulty.EASY);
        add(items, Material.RED_DYE, BingoDifficulty.EASY);
        add(items, Material.BLACK_DYE, BingoDifficulty.EASY);
        add(items, Material.BONE_MEAL, BingoDifficulty.EASY);
        add(items, Material.BONE_BLOCK, BingoDifficulty.EASY);
        add(items, Material.BONE, BingoDifficulty.EASY);
        add(items, Material.MAP, BingoDifficulty.EASY);
        add(items, Material.GRAVEL, BingoDifficulty.EASY);
        add(items, Material.IRON_NUGGET, BingoDifficulty.EASY);
        add(items, Material.GOLD_NUGGET, BingoDifficulty.EASY);
        add(items, Material.RABBIT_HIDE, BingoDifficulty.HARD);
        return List.copyOf(items);
    }

    private static void add(List<BingoItem> items, Material material, BingoDifficulty difficulty) {
        items.add(new BingoItem(material, difficulty));
    }
}
