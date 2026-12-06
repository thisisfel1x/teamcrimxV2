package de.fel1x.teamcrimx.keksturm.setup;

import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Region;
import de.fel1x.teamcrimx.crimxpaper.world.SetupMarkers;
import de.fel1x.teamcrimx.keksturm.arena.ArenaConfig;
import de.fel1x.teamcrimx.keksturm.arena.TeamConfig;
import de.fel1x.teamcrimx.keksturm.game.TeamColor;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * A player setting up a map: the team being set up, the selection of the wand and the changes that
 * {@code /kt setup undo} can take back.
 */
public final class SetupSession {

    /** a change and how to take it back */
    public record Change(String description, Runnable revert) {
    }

    private static final int MAX_UNDO = 50;

    private final ArenaConfig arena;
    private final World world;
    private TeamColor team;
    private @Nullable BlockPos firstCorner;
    private @Nullable BlockPos secondCorner;
    private final Deque<Change> undo = new ArrayDeque<>();
    private final SetupMarkers markers = new SetupMarkers();
    private @Nullable BukkitTask displayTask;

    public SetupSession(ArenaConfig arena, World world) {
        this.arena = arena;
        this.world = world;
        this.team = arena.getTeams().keySet().iterator().next();
    }

    public ArenaConfig getArena() {
        return this.arena;
    }

    public World getWorld() {
        return this.world;
    }

    public TeamColor getTeam() {
        return this.team;
    }

    public TeamConfig getTeamConfig() {
        return this.arena.getTeams().get(this.team);
    }

    public void setTeam(TeamColor team) {
        this.team = team;
    }

    /** Cycles through the teams of the map */
    public void nextTeam() {
        List<TeamColor> teams = List.copyOf(this.arena.getTeams().keySet());
        this.team = teams.get((teams.indexOf(this.team) + 1) % teams.size());
    }

    public void setCorner(boolean first, BlockPos pos) {
        if (first) {
            this.firstCorner = pos;
        } else {
            this.secondCorner = pos;
        }
    }

    /** @return the selected region, {@code null} until both corners are set */
    public @Nullable Region getSelection() {
        return this.firstCorner != null && this.secondCorner != null ? Region.of(this.firstCorner, this.secondCorner) : null;
    }

    public void record(String description, Runnable revert) {
        this.undo.push(new Change(description, revert));
        while (this.undo.size() > MAX_UNDO) {
            this.undo.removeLast();
        }
    }

    /** @return the change that was taken back, {@code null} if there is none */
    public @Nullable Change undo() {
        Change change = this.undo.poll();
        if (change != null) {
            change.revert().run();
        }
        return change;
    }

    public SetupMarkers getMarkers() {
        return this.markers;
    }

    public boolean isDisplaying() {
        return this.displayTask != null;
    }

    public void setDisplayTask(@Nullable BukkitTask displayTask) {
        this.displayTask = displayTask;
    }

    /** Removes labels and particles */
    public void hideDisplay() {
        if (this.displayTask != null) {
            this.displayTask.cancel();
            this.displayTask = null;
        }
        this.markers.clear();
    }
}
