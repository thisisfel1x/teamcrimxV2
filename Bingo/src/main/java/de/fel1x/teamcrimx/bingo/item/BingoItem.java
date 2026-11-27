package de.fel1x.teamcrimx.bingo.item;

import org.bukkit.Material;

/**
 * An item which can appear on the bingo card.
 */
public record BingoItem(Material material, BingoDifficulty difficulty) {
}
