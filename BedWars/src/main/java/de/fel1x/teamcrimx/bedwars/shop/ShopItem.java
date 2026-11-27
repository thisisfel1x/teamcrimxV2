package de.fel1x.teamcrimx.bedwars.shop;

import de.fel1x.teamcrimx.bedwars.arena.ResourceType;
import de.fel1x.teamcrimx.bedwars.game.TeamColor;
import org.bukkit.inventory.ItemStack;

import java.util.function.Function;

/**
 * An offer of the shop.
 *
 * @param category where it is listed
 * @param price    currency and amount for one bundle
 * @param item     creates the bought bundle - some items are colored in the team color
 * @param bulk     whether shift click buys up to a stack (blocks, food, arrows) or just one bundle (tools, armor)
 */
public record ShopItem(ShopCategory category, ResourceType currency, int price, Function<TeamColor, ItemStack> item, boolean bulk) {
}
