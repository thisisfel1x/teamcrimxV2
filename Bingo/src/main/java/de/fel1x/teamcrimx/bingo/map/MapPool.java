package de.fel1x.teamcrimx.bingo.map;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.map.MapView;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Map ids of the server. Every new map takes an id for good, so the maps of a closed match are
 * handed to the next match instead of creating new ones. Main thread only.
 */
public final class MapPool {

    private final Deque<MapView> free = new ArrayDeque<>();

    /** @return an empty, locked map without renderers */
    public MapView acquire(World world) {
        MapView view = this.free.poll();
        if (view == null) {
            view = Bukkit.createMap(world);
        } else {
            view.setWorld(world);
        }
        view.getRenderers().forEach(view::removeRenderer);
        view.setTrackingPosition(false);
        view.setUnlimitedTracking(false);
        view.setLocked(true);
        return view;
    }

    public void release(MapView view) {
        view.getRenderers().forEach(view::removeRenderer);
        this.free.add(view);
    }
}
