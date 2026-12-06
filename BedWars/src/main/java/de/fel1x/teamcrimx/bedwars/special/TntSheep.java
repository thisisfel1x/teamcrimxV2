package de.fel1x.teamcrimx.bedwars.special;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A sheep in the team color that runs to the nearest enemy and explodes after five seconds.
 * The explosion only destroys player placed blocks ({@link de.fel1x.teamcrimx.bedwars.listener.BlockListener})
 * and only hurts enemies ({@link de.fel1x.teamcrimx.bedwars.listener.CombatListener}).
 */
public final class TntSheep {

    private static final int FUSE_TICKS = 100;
    private static final int UPDATE_TICKS = 5;
    private static final double TARGET_RANGE = 30;
    private static final float POWER = 3.5f;

    private static NamespacedKey ownerKey;

    private final BedWarsMatch match;
    private final Player owner;
    private final BedWarsTeam team;
    private final Sheep sheep;
    private BukkitTask task;
    private int ticks;

    private TntSheep(BedWarsMatch match, Player owner, BedWarsTeam team, Location location) {
        this.match = match;
        this.owner = owner;
        this.team = team;
        this.sheep = location.getWorld().spawn(location, Sheep.class, sheep -> {
            sheep.setColor(team.getColor().getDyeColor());
            sheep.customName(Component.text("TNT-Schaf", NamedTextColor.RED));
            sheep.setCustomNameVisible(true);
            sheep.setPersistent(false);
            sheep.setAgeLock(true);
            var speed = sheep.getAttribute(Attribute.MOVEMENT_SPEED);
            if (speed != null) {
                speed.setBaseValue(0.35);
            }
            sheep.getPersistentDataContainer().set(key(match.getPlugin()), PersistentDataType.STRING, owner.getUniqueId().toString());
        });
    }

    public static void spawn(BedWarsMatch match, Player owner, BedWarsTeam team, Location location) {
        TntSheep tntSheep = new TntSheep(match, owner, team, location);
        tntSheep.task = match.tasks().timer(tntSheep::tick, 0L, UPDATE_TICKS);
    }

    /**
     * @return the player who spawned the sheep, or {@code null} if the entity is no TNT sheep
     */
    public static @Nullable UUID getOwner(Entity entity) {
        if (ownerKey == null || !(entity instanceof Sheep)) {
            return null;
        }
        String value = entity.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        return value != null ? UUID.fromString(value) : null;
    }

    private static NamespacedKey key(BedWars bedWars) {
        if (ownerKey == null) {
            ownerKey = new NamespacedKey(bedWars, "bw_sheep_owner");
        }
        return ownerKey;
    }

    private void tick() {
        if (!this.sheep.isValid()) {
            this.task.cancel();
            return;
        }
        this.ticks += UPDATE_TICKS;
        if (this.ticks >= FUSE_TICKS) {
            this.task.cancel();
            Location location = this.sheep.getLocation();
            this.sheep.remove();
            location.getWorld().createExplosion(this.owner.isOnline() ? this.owner : null, location, POWER, false, true);
            return;
        }

        // flashes faster shortly before the explosion
        boolean flash = this.ticks > FUSE_TICKS - 40 ? (this.ticks / UPDATE_TICKS) % 2 == 0 : (this.ticks / 10) % 2 == 0;
        this.sheep.setColor(flash ? DyeColor.WHITE : this.team.getColor().getDyeColor());

        Player target = this.findTarget();
        if (target != null) {
            this.sheep.getPathfinder().moveTo(target, 1.6);
        }
    }

    private @Nullable Player findTarget() {
        BedWarsGame game = this.match.getGame();
        Player nearest = null;
        double nearestDistance = TARGET_RANGE * TARGET_RANGE;
        for (BedWarsPlayer candidate : game.getAlivePlayers()) {
            Player player = candidate.getPlayer();
            if (candidate.getTeam() == this.team || player.getWorld() != this.sheep.getWorld()) {
                continue;
            }
            double distance = player.getLocation().distanceSquared(this.sheep.getLocation());
            if (distance < nearestDistance) {
                nearest = player;
                nearestDistance = distance;
            }
        }
        return nearest;
    }
}
