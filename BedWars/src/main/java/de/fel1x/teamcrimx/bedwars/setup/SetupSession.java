package de.fel1x.teamcrimx.bedwars.setup;

import de.fel1x.teamcrimx.bedwars.arena.ArenaConfig;
import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.bedwars.arena.SpawnerData;
import de.fel1x.teamcrimx.bedwars.game.TeamColor;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * A player setting up a map.
 */
public final class SetupSession {

    private final ArenaConfig arena;
    private final World world;
    /** {@code null}: spawner tools add global spawners (middle island) */
    private @Nullable TeamColor team;
    private @Nullable BlockPos firstCorner;
    private @Nullable BlockPos secondCorner;
    /** for /bw setup undo: the lists spawners were added to, newest first */
    private final Deque<UndoEntry> undo = new ArrayDeque<>();

    public record UndoEntry(List<SpawnerData> list, SpawnerData spawner) {
    }

    public SetupSession(ArenaConfig arena, World world) {
        this.arena = arena;
        this.world = world;
        this.firstCorner = arena.getBoundsMin();
        this.secondCorner = arena.getBoundsMax();
        this.team = arena.getTeams().keySet().iterator().next();
    }

    public ArenaConfig getArena() {
        return this.arena;
    }

    public World getWorld() {
        return this.world;
    }

    public @Nullable TeamColor getTeam() {
        return this.team;
    }

    public void setTeam(@Nullable TeamColor team) {
        this.team = team;
    }

    /**
     * Cycles through all teams of the map and then "global".
     */
    public void nextTeam() {
        List<TeamColor> teams = List.copyOf(this.arena.getTeams().keySet());
        if (this.team == null) {
            this.team = teams.getFirst();
            return;
        }
        int index = teams.indexOf(this.team) + 1;
        this.team = index < teams.size() ? teams.get(index) : null;
    }

    /**
     * @return {@code true} once both corners are set and the bounds were updated
     */
    public boolean setCorner(boolean first, BlockPos pos) {
        if (first) {
            this.firstCorner = pos;
        } else {
            this.secondCorner = pos;
        }
        if (this.firstCorner != null && this.secondCorner != null) {
            this.arena.setBounds(this.firstCorner, this.secondCorner);
            return true;
        }
        return false;
    }

    public void addSpawner(List<SpawnerData> list, SpawnerData spawner) {
        list.add(spawner);
        this.undo.push(new UndoEntry(list, spawner));
    }

    public @Nullable SpawnerData undo() {
        UndoEntry entry = this.undo.poll();
        if (entry == null) {
            return null;
        }
        entry.list().remove(entry.spawner());
        return entry.spawner();
    }
}
