package de.fel1x.teamcrimx.forceitembattle.item;

import com.destroystokyo.paper.MaterialTags;
import org.bukkit.Material;
import org.bukkit.Tag;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

/**
 * All items a team can be asked to find. Items that are only obtainable in creative mode, too rare or too
 * random for a race are banned by name rules and tags; {@code items.additional-banned} bans more.
 */
public final class ItemPool {

    /**
     * Banned by their exact name. Use this for single items - a substring rule here would accidentally hit
     * unrelated materials
     */
    private static final Set<String> BANNED_EXACT = Set.of(
            // only obtainable in creative mode
            "LIGHT",
            "BUDDING_AMETHYST",
            "REINFORCED_DEEPSLATE",
            "FARMLAND",
            "FROGSPAWN",
            "JIGSAW",
            "MACE"
    );

    /** Banned if the name starts with one of these */
    private static final List<String> BANNED_PREFIXES = List.of(
            // End dimension blocks (END_STONE, END_ROD, END_PORTAL_FRAME, ...) - but not ENDER_PEARL & co
            "END_"
    );

    /** Banned if the name ends with one of these */
    private static final List<String> BANNED_SUFFIXES = List.of(
            // all ores (need silk touch), but not e.g. SPORE_BLOSSOM
            "_ORE",
            "_FROGLIGHT",
            "_SKULL",
            "_HEAD"
    );

    /**
     * Banned if the name contains one of these. Keep these specific enough that they only match the intended
     * family of items
     */
    private static final List<String> BANNED_FRAGMENTS = List.of(
            "COMMAND_BLOCK", "BEDROCK", "BARRIER", "STRUCTURE", "KNOWLEDGE_BOOK", "NETHERITE", "BEACON",
            "SUSPICIOUS_SAND", "SUSPICIOUS_GRAVEL", "TURTLE", "SCULK", "ELYTRA", "SLIME", "SHULKER_", "GOAT_HORN",
            "MUSIC_DISC_", "TIPPED_", "CHORUS", "OMINOUS_BOTTLE", "LINGERING_POTION", "ANCIENT_DEBRIS", "HEAVY_CORE",
            "BREEZE_ROD", "ARMADILLO", "DISC_FRAGMENT", "ECHO_SHARD", "DRAGON_BREATH", "PATTERN", "DEAD", "CORAL",
            "PETRIFIED", "NETHER_STAR", "SNIFFER_EGG", "DIRT_PATH", "WITHER_ROSE", "FERMENTED", "RECOVERY_",
            "SPECTRAL_", "HONEY_", "TEST_", "SPONGE", "PALE", "TORCHFLOWER", "CREAKING", "RESIN", "PHANTOM_MEMBRANE",
            "GHAST_TEAR", "POTTERY_SHERD", "SMITHING_TEMPLATE", "TRIAL_KEY", "SPAWNER", "TRIDENT", "PITCHER_POD",
            "WIND_CHARGE", "TRIM", "WAXED", "EXPOSED", "WEATHERED", "VAULT", "FRAME", "DRAGON_EGG", "BLUE_ICE",
            "DEBUG_STICK"
    );

    private final List<Material> materials;

    public ItemPool(Collection<String> additionalBanned, Logger logger) {
        Set<String> configBanned = new HashSet<>();
        for (String entry : additionalBanned) {
            String name = entry.trim().toUpperCase(Locale.ROOT);
            if (name.isEmpty()) {
                continue;
            }
            if (Material.getMaterial(name) == null) {
                logger.warning("items.additional-banned: unknown material '" + entry + "' is ignored");
                continue;
            }
            configBanned.add(name);
        }

        this.materials = Arrays.stream(Material.values())
                .filter(material -> !material.isLegacy())
                .filter(Material::isItem)
                .filter(material -> !material.isAir())
                .filter(material -> !isBanned(material))
                .filter(material -> !configBanned.contains(material.name()))
                .filter(material -> !MaterialTags.COMMAND_BLOCKS.isTagged(material))
                .filter(material -> !MaterialTags.EXPOSED_COPPER_BLOCKS.isTagged(material))
                .filter(material -> !MaterialTags.INFESTED_BLOCKS.isTagged(material))
                .filter(material -> !MaterialTags.MUSIC_DISCS.isTagged(material))
                .filter(material -> !MaterialTags.OXIDIZED_COPPER_BLOCKS.isTagged(material))
                .filter(material -> !MaterialTags.SKULLS.isTagged(material))
                .filter(material -> !MaterialTags.SPAWN_EGGS.isTagged(material))
                .filter(material -> !MaterialTags.WAXED_COPPER_BLOCKS.isTagged(material))
                .filter(material -> !MaterialTags.WEATHERED_COPPER_BLOCKS.isTagged(material))
                .filter(material -> !MaterialTags.PURPUR.isTagged(material))
                .filter(material -> !Tag.COPPER_GOLEM_STATUES.isTagged(material))
                .filter(material -> !Tag.SHULKER_BOXES.isTagged(material))
                .filter(material -> !Tag.ITEMS_TRIM_MATERIALS.isTagged(material))
                .filter(material -> !Tag.CANDLES.isTagged(material))
                .toList();

        logger.info(this.materials.size() + " items in the pool");
    }

    public List<Material> getMaterials() {
        return this.materials;
    }

    /** @return every item of the pool in a new random order */
    public List<Material> shuffled() {
        List<Material> shuffled = new ArrayList<>(this.materials);
        Collections.shuffle(shuffled);
        return shuffled;
    }

    private static boolean isBanned(Material material) {
        String name = material.name();
        return BANNED_EXACT.contains(name)
                || BANNED_PREFIXES.stream().anyMatch(name::startsWith)
                || BANNED_SUFFIXES.stream().anyMatch(name::endsWith)
                || BANNED_FRAGMENTS.stream().anyMatch(name::contains);
    }
}
