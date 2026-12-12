package de.fel1x.teamcrimx.bingo.world;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.keys.tags.BiomeTagKeys;
import org.bukkit.Registry;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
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
    private final List<Biome> possibleBiomes;
    private volatile @Nullable BiomeProvider vanilla;

    /** Main thread only: reads the biome registry */
    public ScaledBiomeProvider(int scale) {
        this.scale = Math.max(1, scale);
        // the server asks for the possible biomes while it still builds the world, before the vanilla
        // provider of the world exists - so they come from the biome tag instead
        Registry<Biome> registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME);
        Collection<Biome> overworld = registry.getTagValues(BiomeTagKeys.IS_OVERWORLD);
        this.possibleBiomes = List.copyOf(overworld.isEmpty() ? registry.stream().toList() : new ArrayList<>(overworld));
    }

    @Override
    public @NotNull Biome getBiome(@NotNull WorldInfo worldInfo, int x, int y, int z) {
        // chunk generation runs on several threads; creating the provider twice is harmless
        BiomeProvider provider = this.vanilla;
        if (provider == null) {
            provider = worldInfo.vanillaBiomeProvider();
            this.vanilla = provider;
        }
        return provider.getBiome(worldInfo, x * this.scale, y, z * this.scale);
    }

    @Override
    public @NotNull List<Biome> getBiomes(@NotNull WorldInfo worldInfo) {
        return this.possibleBiomes;
    }
}
