package de.fel1x.teamcrimx.bedwars.shop;

import de.fel1x.teamcrimx.bedwars.arena.ResourceType;
import de.fel1x.teamcrimx.bedwars.game.TeamColor;
import de.fel1x.teamcrimx.bedwars.special.SpecialItem;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static de.fel1x.teamcrimx.bedwars.arena.ResourceType.BRONZE;
import static de.fel1x.teamcrimx.bedwars.arena.ResourceType.GOLD;
import static de.fel1x.teamcrimx.bedwars.arena.ResourceType.IRON;

/**
 * The classic GommeHD.net BedWars shop (bronze, iron, gold).
 */
public final class ShopCatalog {

    private static final List<ShopItem> ITEMS = create();

    private ShopCatalog() {
    }

    public static List<ShopItem> items(ShopCategory category) {
        return ITEMS.stream().filter(item -> item.category() == category).toList();
    }

    private static List<ShopItem> create() {
        List<ShopItem> items = new ArrayList<>();

        // ---------------------------------------------------------------- blocks
        add(items, ShopCategory.BLOCKS, BRONZE, 4, true, color -> new ItemStack(Material.SANDSTONE, 16));
        add(items, ShopCategory.BLOCKS, BRONZE, 7, true, color -> new ItemStack(Material.END_STONE));
        add(items, ShopCategory.BLOCKS, IRON, 3, true, color -> new ItemStack(Material.IRON_BLOCK));
        add(items, ShopCategory.BLOCKS, BRONZE, 4, true, color -> new ItemStack(color.getGlass()));
        add(items, ShopCategory.BLOCKS, BRONZE, 15, true, color -> new ItemStack(Material.GLOWSTONE));
        add(items, ShopCategory.BLOCKS, BRONZE, 1, true, color -> new ItemStack(Material.LADDER));
        add(items, ShopCategory.BLOCKS, IRON, 1, true, color -> new ItemStack(Material.CHEST));
        add(items, ShopCategory.BLOCKS, GOLD, 1, false, color -> special(Material.ENDER_CHEST, "Teamkiste", SpecialItem.TEAM_CHEST,
                "Öffnet die Kiste deines Teams"));

        // ---------------------------------------------------------------- armor
        add(items, ShopCategory.ARMOR, BRONZE, 1, false, color -> leather(Material.LEATHER_HELMET, color));
        add(items, ShopCategory.ARMOR, BRONZE, 1, false, color -> leather(Material.LEATHER_LEGGINGS, color));
        add(items, ShopCategory.ARMOR, BRONZE, 1, false, color -> leather(Material.LEATHER_BOOTS, color));
        add(items, ShopCategory.ARMOR, IRON, 1, false, color -> enchanted(Material.CHAINMAIL_CHESTPLATE, "Brustplatte Lv. 1",
                Enchantment.PROTECTION, 1));
        add(items, ShopCategory.ARMOR, IRON, 3, false, color -> enchanted(Material.CHAINMAIL_CHESTPLATE, "Brustplatte Lv. 2",
                Enchantment.PROTECTION, 2));
        add(items, ShopCategory.ARMOR, IRON, 7, false, color -> enchanted(Material.CHAINMAIL_CHESTPLATE, "Brustplatte Lv. 3",
                Enchantment.PROTECTION, 3));

        // ---------------------------------------------------------------- pickaxes
        add(items, ShopCategory.PICKAXES, BRONZE, 4, false, color -> enchanted(Material.WOODEN_PICKAXE, "Holzspitzhacke",
                Enchantment.EFFICIENCY, 1));
        add(items, ShopCategory.PICKAXES, IRON, 2, false, color -> enchanted(Material.STONE_PICKAXE, "Steinspitzhacke",
                Enchantment.EFFICIENCY, 1));
        add(items, ShopCategory.PICKAXES, GOLD, 1, false, color -> enchanted(Material.IRON_PICKAXE, "Eisenspitzhacke",
                Enchantment.EFFICIENCY, 3));

        // ---------------------------------------------------------------- swords
        add(items, ShopCategory.SWORDS, BRONZE, 8, false, color -> enchanted(Material.STICK, "Knüppel", Enchantment.KNOCKBACK, 1));
        add(items, ShopCategory.SWORDS, IRON, 1, false, color -> enchanted(Material.GOLDEN_SWORD, "Goldschwert Lv. 1"));
        add(items, ShopCategory.SWORDS, IRON, 3, false, color -> enchanted(Material.GOLDEN_SWORD, "Goldschwert Lv. 2",
                Enchantment.SHARPNESS, 1));
        add(items, ShopCategory.SWORDS, IRON, 7, false, color -> enchanted(Material.GOLDEN_SWORD, "Goldschwert Lv. 3",
                Enchantment.SHARPNESS, 2));
        add(items, ShopCategory.SWORDS, GOLD, 5, false, color -> enchanted(Material.IRON_SWORD, "Eisenschwert",
                Enchantment.SHARPNESS, 1, Enchantment.KNOCKBACK, 1));

        // ---------------------------------------------------------------- bows
        add(items, ShopCategory.BOWS, GOLD, 3, false, color -> enchanted(Material.BOW, "Bogen Lv. 1", Enchantment.INFINITY, 1));
        add(items, ShopCategory.BOWS, GOLD, 7, false, color -> enchanted(Material.BOW, "Bogen Lv. 2",
                Enchantment.INFINITY, 1, Enchantment.POWER, 1));
        add(items, ShopCategory.BOWS, GOLD, 13, false, color -> enchanted(Material.BOW, "Bogen Lv. 3",
                Enchantment.INFINITY, 1, Enchantment.POWER, 1, Enchantment.PUNCH, 1));
        add(items, ShopCategory.BOWS, GOLD, 1, true, color -> new ItemStack(Material.ARROW));

        // ---------------------------------------------------------------- food
        add(items, ShopCategory.FOOD, BRONZE, 1, true, color -> new ItemStack(Material.APPLE));
        add(items, ShopCategory.FOOD, BRONZE, 2, true, color -> new ItemStack(Material.COOKED_BEEF));
        add(items, ShopCategory.FOOD, IRON, 1, true, color -> new ItemStack(Material.CAKE));
        add(items, ShopCategory.FOOD, GOLD, 2, true, color -> new ItemStack(Material.GOLDEN_APPLE));

        // ---------------------------------------------------------------- potions
        add(items, ShopCategory.POTIONS, IRON, 3, false, color -> potion("Heiltrank Lv. 1", PotionEffectType.INSTANT_HEALTH, 1, 0));
        add(items, ShopCategory.POTIONS, IRON, 5, false, color -> potion("Heiltrank Lv. 2", PotionEffectType.INSTANT_HEALTH, 1, 1));
        add(items, ShopCategory.POTIONS, IRON, 7, false, color -> potion("Schnelligkeitstrank", PotionEffectType.SPEED, 180 * 20, 0));
        add(items, ShopCategory.POTIONS, GOLD, 7, false, color -> potion("Stärketrank", PotionEffectType.STRENGTH, 45 * 20, 0));
        add(items, ShopCategory.POTIONS, GOLD, 5, false, color -> potion("Unsichtbarkeitstrank", PotionEffectType.INVISIBILITY, 45 * 20, 0));

        // ---------------------------------------------------------------- special
        add(items, ShopCategory.SPECIAL, BRONZE, 16, true, color -> named(Material.COBWEB, "Spinnennetz", "Verschwindet nach 20 Sekunden"));
        add(items, ShopCategory.SPECIAL, IRON, 5, false, color -> durability(Material.FISHING_ROD, "Angel", 15));
        add(items, ShopCategory.SPECIAL, IRON, 7, false, color -> durability(Material.FLINT_AND_STEEL, "Feuerzeug", 4));
        add(items, ShopCategory.SPECIAL, GOLD, 3, true, color -> named(Material.TNT, "TNT", "Zündet sofort beim Platzieren"));
        add(items, ShopCategory.SPECIAL, GOLD, 3, false, color -> special(Material.BLAZE_ROD, "Rettungsplattform", SpecialItem.RESCUE_PLATFORM,
                "Rechtsklick in der Luft erzeugt eine Plattform unter dir"));
        add(items, ShopCategory.SPECIAL, GOLD, 11, true, color -> new ItemStack(Material.ENDER_PEARL));
        add(items, ShopCategory.SPECIAL, BRONZE, 64, false, color -> special(Material.SHEEP_SPAWN_EGG, "TNT-Schaf", SpecialItem.TNT_SHEEP,
                "Läuft zum nächsten Gegner und explodiert"));
        add(items, ShopCategory.SPECIAL, IRON, 3, true, color -> special(Material.GUNPOWDER, "Warp-Pulver", SpecialItem.WARP_POWDER,
                "Teleportiert dich nach 3 Sekunden zu deiner Basis"));
        add(items, ShopCategory.SPECIAL, IRON, 10, false, color -> special(Material.FEATHER, "Fallschirm", SpecialItem.PARACHUTE,
                "Rechtsklick im Fall bremst dich ab"));

        return List.copyOf(items);
    }

    private static void add(List<ShopItem> items, ShopCategory category, ResourceType currency, int price, boolean bulk,
                            Function<TeamColor, ItemStack> item) {
        items.add(new ShopItem(category, currency, price, item, bulk));
    }

    private static ItemStack leather(Material material, TeamColor color) {
        return new ItemBuilder(material).setLeatherArmorColor(color.getArmorColor())
                .addEnchant(Enchantment.UNBREAKING, 1).toItemStack();
    }

    /** Unbreaking I plus the given enchantments (enchantment, level, enchantment, level, ...) */
    private static ItemStack enchanted(Material material, String name, Object... enchantments) {
        ItemBuilder builder = new ItemBuilder(material).setName(Messages.item(name, NamedTextColor.YELLOW))
                .addEnchant(Enchantment.UNBREAKING, 1);
        for (int i = 0; i + 1 < enchantments.length; i += 2) {
            builder.addEnchant((Enchantment) enchantments[i], (Integer) enchantments[i + 1]);
        }
        return builder.toItemStack();
    }

    private static ItemStack potion(String name, PotionEffectType type, int duration, int amplifier) {
        return new ItemBuilder(Material.POTION).setName(Messages.item(name, NamedTextColor.YELLOW))
                .editMeta(meta -> ((PotionMeta) meta).addCustomEffect(new PotionEffect(type, duration, amplifier), true))
                .toItemStack();
    }

    private static ItemStack named(Material material, String name, String description) {
        return new ItemBuilder(material).setName(Messages.item(name, NamedTextColor.YELLOW))
                .setLore(Messages.item(description, NamedTextColor.GRAY)).toItemStack();
    }

    private static ItemStack durability(Material material, String name, int uses) {
        return new ItemBuilder(material).setName(Messages.item(name, NamedTextColor.YELLOW))
                .setLore(Messages.item(uses + " Benutzungen", NamedTextColor.GRAY))
                .editMeta(meta -> ((Damageable) meta).setMaxDamage(uses)).toItemStack();
    }

    private static ItemStack special(Material material, String name, SpecialItem special, String description) {
        return new ItemBuilder(material).setName(Messages.item(name, NamedTextColor.YELLOW))
                .setLore(Messages.item(description, NamedTextColor.GRAY))
                .editMeta(special::mark).toItemStack();
    }
}
