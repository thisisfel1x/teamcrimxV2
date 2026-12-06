package de.fel1x.teamcrimx.keksturm.shop;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.keksturm.game.TeamColor;
import de.fel1x.teamcrimx.keksturm.item.SpecialItem;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.function.BiFunction;

/**
 * The items of the trader. Prices come from the configuration ({@code trader}).
 */
public enum TraderItem {

    STONE_SWORD(Category.COMBAT, "", false, (color, settings) -> new ItemStack(Material.STONE_SWORD)),
    IRON_SWORD(Category.COMBAT, "", false, (color, settings) -> new ItemStack(Material.IRON_SWORD)),
    BOW(Category.COMBAT, "", false, (color, settings) -> new ItemStack(Material.BOW)),
    ARROW(Category.COMBAT, "", true, (color, settings) -> new ItemStack(Material.ARROW)),
    SPECTRAL_ARROW(Category.COMBAT, "Getroffene leuchten kurz", true, (color, settings) -> new ItemStack(Material.SPECTRAL_ARROW)),
    CHAINMAIL(Category.COMBAT, "", false, (color, settings) -> new ItemStack(Material.CHAINMAIL_CHESTPLATE)),
    GOLDEN_APPLE(Category.COMBAT, "", true, (color, settings) -> new ItemStack(Material.GOLDEN_APPLE)),

    GOLDEN_AXE(Category.ITEMS, "Werkzeug ohne Angriffsschaden", false, (color, settings) -> new ItemStack(Material.GOLDEN_AXE)),
    JUMP_POTION(Category.ITEMS, "", false, (color, settings) ->
            potion(Color.LIME, "Trank der Sprungkraft II", new PotionEffect(PotionEffectType.JUMP_BOOST, 90 * 20, 1))),
    INVISIBILITY(Category.ITEMS, "Unsichtbar, die Rüstung bleibt sichtbar", false, (color, settings) ->
            potion(Color.GRAY, "Unsichtbarkeitstrank", new PotionEffect(PotionEffectType.INVISIBILITY, settings.invisibilitySeconds() * 20, 0))),
    TOWER(Category.ITEMS, SpecialItem.TOWER.getDescription(), true, (color, settings) -> SpecialItem.TOWER.create()),
    TELEPORTER(Category.ITEMS, SpecialItem.TELEPORTER.getDescription(), true, (color, settings) -> SpecialItem.TELEPORTER.create()),
    COOKIE_BREAKER(Category.ITEMS, SpecialItem.COOKIE_BREAKER.getDescription(), false, (color, settings) ->
            SpecialItem.cookieBreaker(settings.breakerUses())),

    COBWEB(Category.BLOCKS, "Verschwindet kurz nach dem Platzieren", true, (color, settings) -> new ItemStack(Material.COBWEB)),
    SANDSTONE(Category.BLOCKS, "Baublock", true, (color, settings) -> new ItemStack(Material.SANDSTONE)),
    CLOUD_BLOCK(Category.BLOCKS, SpecialItem.CLOUD_BLOCK.getDescription(), true, (color, settings) -> SpecialItem.CLOUD_BLOCK.create()),
    TNT(Category.BLOCKS, "Zündet sofort, darf am Turm stehen", true, (color, settings) -> new ItemStack(Material.TNT)),
    MINE(Category.BLOCKS, SpecialItem.MINE.getDescription(), true, (color, settings) -> SpecialItem.MINE.create()),
    TRAP(Category.BLOCKS, SpecialItem.TRAP.getDescription(), true, (color, settings) -> SpecialItem.TRAP.create());

    public enum Category {
        COMBAT("Kampf", Material.STONE_SWORD),
        ITEMS("Items", Material.POTION),
        BLOCKS("Blöcke", Material.SANDSTONE),
        MACHINES("Maschinen", Material.FURNACE);

        private final String displayName;
        private final Material icon;

        Category(String displayName, Material icon) {
            this.displayName = displayName;
            this.icon = icon;
        }

        public String getDisplayName() {
            return this.displayName;
        }

        public Material getIcon() {
            return this.icon;
        }
    }

    /** Values of the configuration some items need */
    public record ItemSettings(int invisibilitySeconds, int breakerUses) {
    }

    private final Category category;
    private final String description;
    private final boolean stackable;
    private final BiFunction<TeamColor, ItemSettings, ItemStack> factory;

    TraderItem(Category category, String description, boolean stackable, BiFunction<TeamColor, ItemSettings, ItemStack> factory) {
        this.category = category;
        this.description = description;
        this.stackable = stackable;
        this.factory = factory;
    }

    public Category getCategory() {
        return this.category;
    }

    public String getDescription() {
        return this.description;
    }

    /** @return {@code true} if a shift click buys a stack of 16 */
    public boolean isStackable() {
        return this.stackable;
    }

    public ItemStack create(TeamColor color, ItemSettings settings) {
        return this.factory.apply(color, settings);
    }

    private static ItemStack potion(Color color, String name, PotionEffect effect) {
        return new ItemBuilder(Material.POTION)
                .setName(Messages.itemName(name, NamedTextColor.AQUA))
                .editMeta(meta -> {
                    if (meta instanceof PotionMeta potionMeta) {
                        potionMeta.setColor(color);
                        potionMeta.addCustomEffect(effect, true);
                    }
                })
                .toItemStack();
    }
}
