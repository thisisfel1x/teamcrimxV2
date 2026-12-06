package de.fel1x.teamcrimx.forceitembattle.game;

import de.fel1x.teamcrimx.crimxpaper.game.stats.PlayerStats;
import de.fel1x.teamcrimx.forceitembattle.team.FibTeam;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Everything ForceItemBattle knows about a player. Kept by unique id: a player who leaves during the round stays
 * in the team and continues after a rejoin.
 */
public final class FibPlayer {

    private final UUID uniqueId;
    private final String name;
    // read by the asynchronous chat
    private volatile @Nullable FibTeam team;
    private volatile boolean spectator;

    private PlayerStats stats = PlayerStats.EMPTY;
    private boolean loaded;
    private boolean writtenGG;
    private @Nullable ArmorStand itemDisplay;

    public FibPlayer(Player player) {
        this.uniqueId = player.getUniqueId();
        this.name = player.getName();
    }

    public UUID getUniqueId() {
        return this.uniqueId;
    }

    public String getName() {
        return this.name;
    }

    /** @return the Bukkit player, {@code null} while offline */
    public @Nullable Player getPlayer() {
        return Bukkit.getPlayer(this.uniqueId);
    }

    public @Nullable FibTeam getTeam() {
        return this.team;
    }

    /** Moves the player into another team, {@code null} removes the team */
    public void setTeam(@Nullable FibTeam team) {
        FibTeam previous = this.team;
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

    // ---------------------------------------------------------------- item above the head

    /**
     * Shows the item above the head of the player: an invisible armor stand riding the player. Recreated
     * whenever the item changes or the player changed the world (passengers do not travel through portals).
     */
    public void showItem(@Nullable Material material) {
        this.removeItem();
        Player player = this.getPlayer();
        if (player == null || material == null) {
            return;
        }
        ArmorStand stand = player.getWorld().spawn(player.getLocation(), ArmorStand.class, armorStand -> {
            armorStand.setInvisible(true);
            armorStand.setInvulnerable(true);
            armorStand.setSilent(true);
            // never saved to disk, it is recreated whenever needed
            armorStand.setPersistent(false);
            armorStand.setItem(EquipmentSlot.HEAD, new ItemStack(material));
            // other players must not take the item off the stand
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                armorStand.addEquipmentLock(slot, ArmorStand.LockType.REMOVING_OR_CHANGING);
            }
        });
        player.addPassenger(stand);
        this.itemDisplay = stand;
    }

    public void removeItem() {
        if (this.itemDisplay != null) {
            this.itemDisplay.remove();
            this.itemDisplay = null;
        }
        Player player = this.getPlayer();
        if (player != null) {
            // leftovers, e.g. after a reload
            player.getPassengers().stream().filter(ArmorStand.class::isInstance).forEach(passenger -> {
                player.removePassenger(passenger);
                passenger.remove();
            });
        }
    }
}
