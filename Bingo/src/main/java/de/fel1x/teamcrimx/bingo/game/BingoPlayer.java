package de.fel1x.teamcrimx.bingo.game;

import de.fel1x.teamcrimx.crimxpaper.game.stats.PlayerStats;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

/**
 * Everything Bingo knows about an online player.
 */
public final class BingoPlayer {

    private final Player player;
    private @Nullable BingoTeam team;
    private PlayerStats stats = PlayerStats.EMPTY;
    private boolean loaded;
    private boolean writtenGG;
    /** Materials the player crafted since the last inventory check - counts as "crafted" */
    private final Set<Material> recentlyCrafted = EnumSet.noneOf(Material.class);

    public BingoPlayer(Player player) {
        this.player = player;
    }

    public Player getPlayer() {
        return this.player;
    }

    public @Nullable BingoTeam getTeam() {
        return this.team;
    }

    public void setTeam(@Nullable BingoTeam team) {
        if (this.team != null) {
            this.team.getMembers().remove(this.player);
        }
        this.team = team;
        if (team != null) {
            team.getMembers().add(this.player);
        }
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

    public Set<Material> getRecentlyCrafted() {
        return this.recentlyCrafted;
    }
}
