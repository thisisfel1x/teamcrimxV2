package de.fel1x.teamcrimx.crimxpaper.cosmetic;

import de.fel1x.teamcrimx.crimxapi.cosmetic.CosmeticCategory;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.effects.CelebrationEffect;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.effects.CompanionEffect;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.effects.HaloEffect;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.effects.RingEffect;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.gadgets.ChickenBombGadget;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.gadgets.FunGunGadget;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.gadgets.GrapplingHookGadget;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.gadgets.MelonThrowerGadget;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.gadgets.PaintballGunGadget;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.win.FireworkWinEffect;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.win.FortniteWinEffect;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiFunction;

/**
 * All cosmetics of the network. The enum name is the id which is stored in the database.
 */
public enum CosmeticRegistry {

    /* EFFECT */
    COMPANION_EFFECT(CompanionEffect::new, CosmeticCategory.EFFECT),
    RING_EFFECT(RingEffect::new, CosmeticCategory.EFFECT),
    CELEBRATION_EFFECT(CelebrationEffect::new, CosmeticCategory.EFFECT),
    HALO_EFFECT(HaloEffect::new, CosmeticCategory.EFFECT),

    /* GADGET */
    CHICKEN_BOMB_GADGET(ChickenBombGadget::new, CosmeticCategory.GADGETS),
    FUN_GUN_GADGET(FunGunGadget::new, CosmeticCategory.GADGETS),
    MELON_THROWER_GADGET(MelonThrowerGadget::new, CosmeticCategory.GADGETS),
    GRAPPLING_HOOK(GrapplingHookGadget::new, CosmeticCategory.GADGETS),
    PAINTBALL_GUN_GADGET(PaintballGunGadget::new, CosmeticCategory.GADGETS),

    /* WIN */
    FIREWORK_WIN_ANIMATION(FireworkWinEffect::new, CosmeticCategory.WIN_ANIMATION),
    FORTNITE_WIN_ANIMATION(FortniteWinEffect::new, CosmeticCategory.WIN_ANIMATION);

    private final BiFunction<Player, CrimxPaper, ? extends BaseCosmetic> factory;
    private final CosmeticCategory cosmeticCategory;
    private BaseCosmetic descriptor;

    CosmeticRegistry(BiFunction<Player, CrimxPaper, ? extends BaseCosmetic> factory, CosmeticCategory cosmeticCategory) {
        this.factory = factory;
        this.cosmeticCategory = cosmeticCategory;
    }

    public static @Nullable CosmeticRegistry byId(@Nullable String id) {
        if (id == null) {
            return null;
        }
        try {
            return valueOf(id);
        } catch (IllegalArgumentException ignored) {
            return null; // cosmetic was removed from the game
        }
    }

    public static List<CosmeticRegistry> filterByCategory(CosmeticCategory cosmeticCategory) {
        return Arrays.stream(values())
                .filter(cosmetic -> cosmetic.getCosmeticCategory() == cosmeticCategory)
                .toList();
    }

    public CosmeticCategory getCosmeticCategory() {
        return this.cosmeticCategory;
    }

    /**
     * @return a new, not yet started cosmetic for the player
     */
    public BaseCosmetic create(Player player) {
        return this.factory.apply(player, CrimxPaper.getInstance());
    }

    /**
     * @return a shared instance without a player - only for reading name, description, icon and price
     */
    public InventoryCosmetic descriptor() {
        if (this.descriptor == null) {
            this.descriptor = this.factory.apply(null, CrimxPaper.getInstance());
        }
        return this.descriptor;
    }
}
