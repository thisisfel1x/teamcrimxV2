package de.fel1x.teamcrimx.forceitembattle.game;

import org.bukkit.Material;

/**
 * An item a team completed.
 *
 * @param timestamp when it was completed - the earlier team wins a tie in the ranking
 * @param joker     {@code true} if it was skipped with a joker
 */
public record FoundItem(Material material, long timestamp, boolean joker) {
}
