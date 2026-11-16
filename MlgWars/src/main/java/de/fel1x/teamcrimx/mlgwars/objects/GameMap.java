package de.fel1x.teamcrimx.mlgwars.objects;

import de.fel1x.teamcrimx.mlgwars.enums.Size;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * A playable map. The configuration is read once on startup and kept in memory.
 *
 * @param config content of {@code plugins/MlgWars/maps/<name>.yml}
 */
public record GameMap(String name, String builder, Size size, FileConfiguration config) {
}
