package de.fel1x.teamcrimx.crimxutils.world;

/**
 * A world known to the plugin.
 *
 * @param autoload loaded when the server starts
 */
public record WorldEntry(String name, WorldPreset preset, boolean autoload) {

    public WorldEntry withAutoload(boolean autoload) {
        return new WorldEntry(this.name, this.preset, autoload);
    }
}
