package de.fel1x.teamcrimx.crimxpaper.utils;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

public final class ParticleUtils {

    private ParticleUtils() {
    }

    /**
     * Draws a line of particles between two locations of the same world.
     *
     * @param space distance between two particles
     * @param data  particle data (e.g. {@link Particle.DustOptions}) or {@code null}
     */
    public static <T> void drawLine(Location from, Location to, double space, Particle particle, @Nullable T data) {
        World world = from.getWorld();
        if (world == null || !world.equals(to.getWorld()) || space <= 0) {
            return;
        }

        double distance = from.distance(to);
        Vector point = from.toVector();
        Vector step = to.toVector().subtract(point).normalize().multiply(space);
        for (double covered = 0; covered < distance; covered += space) {
            world.spawnParticle(particle, point.getX(), point.getY(), point.getZ(), 1, 0, 0, 0, 0, data);
            point.add(step);
        }
    }
}
