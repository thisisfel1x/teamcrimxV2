package de.fel1x.teamcrimx.bedwars.game;

import de.fel1x.teamcrimx.crimxpaper.game.stats.PlayerStats;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Everything BedWars knows about an online player.
 */
public final class BedWarsPlayer {

    private final Player player;
    private @Nullable BedWarsTeam team;
    private boolean alive = true;
    private PlayerStats stats = PlayerStats.EMPTY;
    private boolean loaded;
    private boolean writtenGG;
    private int roundKills;

    /** last enemy who hurt the player and when - used to credit void and fall kills */
    private @Nullable UUID lastDamager;
    private long lastDamageTime;
    private long spawnProtectionUntil;

    public BedWarsPlayer(Player player) {
        this.player = player;
    }

    /** Takes over stats and round values of the entry of an earlier connection (rejoin) */
    public void copyFrom(BedWarsPlayer old) {
        this.stats = old.stats;
        this.loaded = old.loaded;
        this.writtenGG = old.writtenGG;
        this.roundKills = old.roundKills;
    }

    public Player getPlayer() {
        return this.player;
    }

    public @Nullable BedWarsTeam getTeam() {
        return this.team;
    }

    public void setTeam(@Nullable BedWarsTeam team) {
        if (this.team != null) {
            this.team.getMembers().remove(this.player);
        }
        this.team = team;
        if (team != null) {
            team.getMembers().add(this.player);
        }
    }

    /** @return {@code false} once the player was eliminated (died without bed or left) */
    public boolean isAlive() {
        return this.alive;
    }

    public void setAlive(boolean alive) {
        this.alive = alive;
    }

    public PlayerStats getStats() {
        return this.stats;
    }

    public void setStats(PlayerStats stats) {
        this.stats = stats;
        this.loaded = true;
    }

    public boolean isLoaded() {
        return this.loaded;
    }

    public boolean hasWrittenGG() {
        return this.writtenGG;
    }

    public void setWrittenGG(boolean writtenGG) {
        this.writtenGG = writtenGG;
    }

    public int getRoundKills() {
        return this.roundKills;
    }

    public void addRoundKill() {
        this.roundKills++;
    }

    public void recordDamage(UUID damager) {
        this.lastDamager = damager;
        this.lastDamageTime = System.currentTimeMillis();
    }

    /**
     * @return the enemy who hurt the player within the given time, or {@code null}
     */
    public @Nullable UUID getRecentDamager(long withinMillis) {
        return this.lastDamager != null && System.currentTimeMillis() - this.lastDamageTime <= withinMillis
                ? this.lastDamager : null;
    }

    public void clearDamage() {
        this.lastDamager = null;
    }

    public boolean hasSpawnProtection() {
        return System.currentTimeMillis() < this.spawnProtectionUntil;
    }

    public void setSpawnProtection(long millis) {
        this.spawnProtectionUntil = System.currentTimeMillis() + millis;
    }
}
