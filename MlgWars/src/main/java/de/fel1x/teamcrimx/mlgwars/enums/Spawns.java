package de.fel1x.teamcrimx.mlgwars.enums;

import org.bukkit.Location;

/**
 * Positions of the currently loaded lobby and map.
 */
public enum Spawns {

    LOBBY,
    SPECTATOR,
    LOC_1,
    LOC_2,
    MIDDLE_1,
    MIDDLE_2;

    private Location location;

    public Location getLocation() {
        return this.location;
    }

    public void setLocation(Location location) {
        this.location = location;
    }
}
