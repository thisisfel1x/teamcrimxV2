package de.fel1x.teamcrimx.crimxpaper.cosmetic;

import de.fel1x.teamcrimx.crimxapi.cosmetic.CosmeticCategory;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionType;

/**
 * Inventory icons of the cosmetic categories (the categories themselves are platform independent).
 */
public final class CosmeticIcons {

    private CosmeticIcons() {
    }

    public static ItemStack of(CosmeticCategory category) {
        return switch (category) {
            case BOOT -> new ItemBuilder(Material.LEATHER_BOOTS)
                    .setName(Messages.itemName("Schuhe", NamedTextColor.DARK_PURPLE))
                    .setLeatherArmorColor(Color.PURPLE).toItemStack();
            case EFFECT -> new ItemBuilder(Material.TIPPED_ARROW)
                    .setName(Messages.itemName("Effekte", NamedTextColor.GREEN))
                    .setArrowEffect(PotionType.LUCK).toItemStack();
            case GADGETS -> new ItemBuilder(Material.BLAZE_ROD)
                    .setName(Messages.itemName("Gadgets", NamedTextColor.YELLOW)).toItemStack();
            case PET -> new ItemBuilder(Material.SADDLE)
                    .setName(Messages.itemName("Pets", NamedTextColor.GOLD)).toItemStack();
            case WIN_ANIMATION -> new ItemBuilder(Material.FIREWORK_ROCKET)
                    .setName(Messages.itemName("Siegesanimationen", NamedTextColor.RED)).toItemStack();
        };
    }
}
