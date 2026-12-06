package de.fel1x.teamcrimx.forceitembattle.world;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Writes the data pack that overrides the {@link OverworldNoise}s (temperature, vegetation, continentalness) for a
 * {@link BiomeSize}. Generated on every start, so it always matches the config.
 */
public final class BiomeSizeDatapack {

    /**
     * Data pack format range the pack declares. 121 is the format of Minecraft 26.3; the lower bound keeps the
     * pack loadable on the versions the standalone plugin supported (1.21.11+)
     */
    private static final int MIN_FORMAT = 94;
    private static final int MAX_FORMAT = 121;

    private BiomeSizeDatapack() {
    }

    /**
     * (Re-)creates the pack in the directory - an existing directory is replaced.
     */
    public static void write(Path directory, BiomeSize biomeSize) throws IOException {
        delete(directory);

        String packMeta = """
                {
                  "pack": {
                    "description": "ForceItemBattle: biome size %s (generated from config.yml on every start)",
                    "min_format": %d,
                    "max_format": %d
                  }
                }
                """.formatted(biomeSize.name(), MIN_FORMAT, MAX_FORMAT);

        Path noiseDirectory = directory.resolve("data/minecraft/worldgen/noise");
        Files.createDirectories(noiseDirectory);
        Files.writeString(directory.resolve("pack.mcmeta"), packMeta, StandardCharsets.UTF_8);

        for (OverworldNoise noise : OverworldNoise.values()) {
            Files.writeString(noiseDirectory.resolve(noise.fileName() + ".json"),
                    noiseJson(noise, biomeSize.firstOctave(noise)), StandardCharsets.UTF_8);
        }
    }

    public static void delete(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }

    /**
     * Writes the noise in both formats: up to 26.2 {@code firstOctave} and {@code amplitudes}, since 26.3
     * {@code base_octave}, {@code base_amplitude}, {@code octave_count} and {@code amplitude_modifiers}.
     * Every version ignores the fields of the other format.
     */
    static String noiseJson(OverworldNoise noise, int firstOctave) {
        double[] amplitudes = noise.amplitudes();
        String amplitudeList = Arrays.stream(amplitudes)
                .mapToObj(amplitude -> String.format(Locale.ROOT, "%.1f", amplitude))
                .collect(Collectors.joining(", "));

        return """
                {
                  "firstOctave": %d,
                  "amplitudes": [%s],
                  "base_octave": %d,
                  "base_amplitude": %s,
                  "octave_count": %d,
                  "amplitude_modifiers": [%s]
                }
                """.formatted(firstOctave, amplitudeList, firstOctave, Double.toString(noise.baseAmplitude()),
                amplitudes.length, amplitudeList);
    }
}
