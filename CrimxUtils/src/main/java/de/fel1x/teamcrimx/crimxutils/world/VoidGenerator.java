package de.fel1x.teamcrimx.crimxutils.world;

import org.bukkit.generator.ChunkGenerator;

/**
 * Generates nothing at all: every chunk stays air. Used for lobbies and maps that are built from scratch.
 * All "should generate" methods default to {@code false} because no vanilla step is wanted.
 */
public final class VoidGenerator extends ChunkGenerator {
}
