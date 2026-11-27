package de.fel1x.teamcrimx.bingo.world;

import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Shrinks the vanilla biomes: the biome at {@code (x, z)} is the vanilla biome at
 * {@code (x * scale, z * scale)}. With a scale of 4 every biome is a quarter as wide, so players
 * reach many different biomes within a few hundred blocks.
 * <p>
 * Only the biome layout changes; the terrain shape stays vanilla. Biome borders therefore do not
 * always follow the landscape (e.g. a small beach patch inland), which is fine for Bingo.
 */
public final class ScaledBiomeProvider extends BiomeProvider {

    private final int scale;

    public ScaledBiomeProvider(int scale) {
        this.scale = Math.max(1, scale);
    }

    @Override
    public @NotNull Biome getBiome(@NotNull WorldInfo worldInfo, int x, int y, int z) {
        return worldInfo.vanillaBiomeProvider().getBiome(worldInfo, x * this.scale, y, z * this.scale);
    }

    @Override
    public @NotNull List<Biome> getBiomes(@NotNull WorldInfo worldInfo) {
        return worldInfo.vanillaBiomeProvider().getBiomes(worldInfo);
    }
}
