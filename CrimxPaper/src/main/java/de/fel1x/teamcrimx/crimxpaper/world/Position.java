package de.fel1x.teamcrimx.crimxpaper.world;

import org.bson.Document;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * A location without world (the world is the arena world at runtime).
 */
public record Position(double x, double y, double z, float yaw, float pitch) {

    public static Position of(Location location) {
        return new Position(location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    public Location toLocation(World world) {
        return new Location(world, this.x, this.y, this.z, this.yaw, this.pitch);
    }

    public Document toDocument() {
        return new Document("x", this.x).append("y", this.y).append("z", this.z)
                .append("yaw", (double) this.yaw).append("pitch", (double) this.pitch);
    }

    public static Position fromDocument(Document document) {
        return new Position(number(document, "x"), number(document, "y"), number(document, "z"),
                (float) number(document, "yaw"), (float) number(document, "pitch"));
    }

    private static double number(Document document, String key) {
        return document.get(key) instanceof Number number ? number.doubleValue() : 0;
    }
}
