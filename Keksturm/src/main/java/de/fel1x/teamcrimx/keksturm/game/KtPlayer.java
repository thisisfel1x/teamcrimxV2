package de.fel1x.teamcrimx.keksturm.game;

import de.fel1x.teamcrimx.crimxpaper.game.stats.PlayerStats;
import de.fel1x.teamcrimx.keksturm.event.ProgressType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Everything Keksturm knows about a player. Kept by unique id: a player who leaves during the round
 * stays in the team and continues with the saved inventory after a rejoin.
 */
public final class KtPlayer {

    private final UUID uniqueId;
    private final String name;
    // read by the asynchronous chat
    private volatile @Nullable KtTeam team;
    private volatile boolean spectator;

    private PlayerStats stats = PlayerStats.EMPTY;
    private boolean loaded;
    private boolean writtenGG;
    private boolean particles = true;
    private boolean descriptions = true;

    private @Nullable ItemStack[] savedInventory;
    private int collectedCookies;
    private final Map<ProgressType, Integer> progress = new EnumMap<>(ProgressType.class);
    private final Set<String> completedProgress = new HashSet<>();

    private @Nullable UUID lastDamager;
    private long lastDamageTime;
    private long spawnProtectionUntil;
    private long towerTeleportReady;
    private long guardSpottedSince;
    private @Nullable BukkitTask teleport;
    private boolean present = true;

    public KtPlayer(Player player) {
        this.uniqueId = player.getUniqueId();
        this.name = player.getName();
    }

    public UUID getUniqueId() {
        return this.uniqueId;
    }

    public String getName() {
        return this.name;
    }

    /** @return the Bukkit player, {@code null} while offline or outside the match */
    public @Nullable Player getPlayer() {
        return this.present ? Bukkit.getPlayer(this.uniqueId) : null;
    }

    /**
     * Marks whether the player is in the match. A player who left can be online in another match of
     * the same server, so being online is not enough.
     */
    public void setPresent(boolean present) {
        this.present = present;
    }

    public @Nullable KtTeam getTeam() {
        return this.team;
    }

    /** Moves the player into another team, {@code null} removes the team */
    public void setTeam(@Nullable KtTeam team) {
        KtTeam previous = this.team;
        if (previous != null) {
            previous.getPlayers().remove(this);
        }
        this.team = team;
        if (team != null && !team.getPlayers().contains(this)) {
            team.getPlayers().add(this);
        }
    }

    /** @return {@code true} if the player watches instead of playing */
    public boolean isSpectator() {
        return this.spectator;
    }

    public void setSpectator(boolean spectator) {
        this.spectator = spectator;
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

    /** @return {@code false} if the player hid the particles ({@code /toggleparticle}) */
    public boolean hasParticles() {
        return this.particles;
    }

    public void setParticles(boolean particles) {
        this.particles = particles;
    }

    /** @return {@code false} if the player hid the descriptions in the shops ({@code /toggledescription}) */
    public boolean hasDescriptions() {
        return this.descriptions;
    }

    public void setDescriptions(boolean descriptions) {
        this.descriptions = descriptions;
    }

    // ---------------------------------------------------------------- rejoin

    /** Remembers the inventory of a player who left during the round */
    public void saveInventory(Player player) {
        this.savedInventory = player.getInventory().getContents().clone();
    }

    /** @return the inventory saved when the player left, once */
    public @Nullable ItemStack[] takeSavedInventory() {
        ItemStack[] inventory = this.savedInventory;
        this.savedInventory = null;
        return inventory;
    }

    // ---------------------------------------------------------------- statistics and progress

    public int getCollectedCookies() {
        return this.collectedCookies;
    }

    public void addCollectedCookies(int amount) {
        this.collectedCookies += amount;
    }

    /** @return the new counter of the type */
    public int addProgress(ProgressType type, int amount) {
        return this.progress.merge(type, amount, Integer::sum);
    }

    public int getProgress(ProgressType type) {
        return this.progress.getOrDefault(type, 0);
    }

    /** @return {@code true} the first time - only then the reward is given */
    public boolean complete(String progressId) {
        return this.completedProgress.add(progressId);
    }

    public boolean isCompleted(String progressId) {
        return this.completedProgress.contains(progressId);
    }

    // ---------------------------------------------------------------- combat

    public void recordDamage(UUID damager) {
        this.lastDamager = damager;
        this.lastDamageTime = System.currentTimeMillis();
    }

    /** @return the enemy who hurt the player within the given time, or {@code null} */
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

    /** @return milliseconds until the tower teleport can be used again */
    public long getTowerTeleportCooldown() {
        return Math.max(0, this.towerTeleportReady - System.currentTimeMillis());
    }

    public void setTowerTeleportCooldown(long millis) {
        this.towerTeleportReady = System.currentTimeMillis() + millis;
    }

    /** @return since when a guard of an enemy tower sees the player, 0 if none does */
    public long getGuardSpottedSince() {
        return this.guardSpottedSince;
    }

    public void setGuardSpottedSince(long guardSpottedSince) {
        this.guardSpottedSince = guardSpottedSince;
    }

    public @Nullable BukkitTask getTeleport() {
        return this.teleport;
    }

    public void setTeleport(@Nullable BukkitTask teleport) {
        this.teleport = teleport;
    }

    /** Stops a running teleporter */
    public void cancelTeleport() {
        if (this.teleport != null) {
            this.teleport.cancel();
            this.teleport = null;
        }
    }
}
