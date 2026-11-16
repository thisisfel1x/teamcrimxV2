package de.fel1x.teamcrimx.crimxpaper.cosmetic;

import de.fel1x.teamcrimx.crimxapi.cosmetic.CosmeticCategory;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Particle effect around a player. {@link #run()} is called every two ticks while the effect is active.
 */
public abstract class EffectCosmetic extends BaseCosmetic {

    public EffectCosmetic(Player player, CrimxPaper plugin) {
        super(player, plugin);
    }

    @Override
    public CosmeticCategory getCosmeticCategory() {
        return CosmeticCategory.EFFECT;
    }

    @Override
    public int getCost() {
        return 400;
    }

    @Override
    public double maxDiscount() {
        return 0.2;
    }

    @Override
    public void startCosmetic(Player player) {
        super.startCosmetic(player);
        this.startTimer(0L, 2L);
    }

    protected <T> void spawn(Particle particle, Location location, @Nullable T data) {
        location.getWorld().spawnParticle(particle, location, 1, 0, 0, 0, 0, data);
    }

    /**
     * @param hue any number, wraps around every 360
     */
    protected Color rainbow(int hue) {
        return Color.fromRGB(java.awt.Color.HSBtoRGB((hue % 360) / 360f, 1f, 1f) & 0xFFFFFF);
    }
}
