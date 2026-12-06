package de.fel1x.teamcrimx.crimxpaper.world;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;

import java.util.ArrayList;
import java.util.List;

/**
 * Floating labels which show the positions set up on a map ("Spawn Rot", "Händler Blau", ...).
 * The labels are not persistent and never saved with the map.
 */
public final class SetupMarkers {

    private final List<TextDisplay> labels = new ArrayList<>();

    /**
     * Shows a label above the location.
     */
    public void show(Location location, Component text) {
        TextDisplay display = location.getWorld().spawn(location.clone().add(0, 0.6, 0), TextDisplay.class, entity -> {
            entity.text(text);
            entity.setBillboard(Display.Billboard.CENTER);
            entity.setPersistent(false);
            entity.setSeeThrough(true);
            entity.setShadowed(true);
        });
        this.labels.add(display);
    }

    /** Removes all labels */
    public void clear() {
        this.labels.forEach(TextDisplay::remove);
        this.labels.clear();
    }

    public boolean isEmpty() {
        return this.labels.isEmpty();
    }
}
