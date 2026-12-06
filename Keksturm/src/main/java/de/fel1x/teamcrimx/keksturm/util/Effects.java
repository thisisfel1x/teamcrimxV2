package de.fel1x.teamcrimx.keksturm.util;

import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Particles only for players who did not hide them with {@code /toggleparticle}.
 */
public final class Effects {

    /** particles further away are not sent */
    private static final double RANGE_SQUARED = 64 * 64;

    private Effects() {
    }

    public static void particle(KtGame game, Location location, Particle particle, int count, double offset) {
        particle(game, location, particle, count, offset, null);
    }

    public static <T> void particle(KtGame game, Location location, Particle particle, int count, double offset, @Nullable T data) {
        for (Player player : location.getWorld().getPlayers()) {
            KtPlayer ktPlayer = game.get(player);
            if (ktPlayer != null && !ktPlayer.hasParticles()) {
                continue;
            }
            if (player.getLocation().distanceSquared(location) > RANGE_SQUARED) {
                continue;
            }
            player.spawnParticle(particle, location, count, offset, offset, offset, 0, data);
        }
    }
}
