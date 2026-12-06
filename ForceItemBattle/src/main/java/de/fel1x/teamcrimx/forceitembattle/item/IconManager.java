package de.fel1x.teamcrimx.forceitembattle.item;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Material;
import org.bukkit.plugin.Plugin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;

/**
 * Item icons for text (boss bar). Every icon is a sprite of the resource pack in the gui atlas
 * ({@code fib:icon/<item id>}), shown with a sprite object component. Which icons the pack contains is listed in
 * {@code resourcepack/icons.txt} - an unknown sprite would be rendered as the pink/black "missing texture".
 */
public final class IconManager {

    private static final String ICON_LIST = "resourcepack/icons.txt";
    private static final Key GUI_ATLAS = Key.key(Key.MINECRAFT_NAMESPACE, "gui");
    private static final String SPRITE_NAMESPACE = "fib";

    private final Set<String> icons = new HashSet<>();

    /**
     * @param enabled without the resource pack the sprites do not exist on the client
     */
    public IconManager(Plugin plugin, boolean enabled, ItemPool pool) {
        if (!enabled) {
            return;
        }
        try (InputStream inputStream = plugin.getResource(ICON_LIST)) {
            if (inputStream == null) {
                plugin.getLogger().warning(ICON_LIST + " is missing in the plugin, items are shown without icons");
                return;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
                reader.lines().map(String::trim).filter(line -> !line.isEmpty()).forEach(this.icons::add);
            }
            plugin.getLogger().info(this.icons.size() + " item icons in the resource pack");
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not load " + ICON_LIST + ", items are shown without icons", exception);
            return;
        }

        // items added to the game after the icons were rendered are shown by name only
        List<String> missing = pool.getMaterials().stream().filter(material -> !this.hasIcon(material))
                .map(material -> material.name().toLowerCase(Locale.ROOT)).sorted().toList();
        if (!missing.isEmpty()) {
            plugin.getLogger().warning(missing.size() + " items in the pool have no icon in the resource pack: "
                    + String.join(", ", missing));
        }
    }

    /**
     * @return the icon followed by a space, or an empty component if there is no icon
     */
    public Component iconWithSpace(Material material) {
        if (!this.hasIcon(material)) {
            return Component.empty();
        }
        return Component.object(ObjectContents.sprite(GUI_ATLAS, Key.key(SPRITE_NAMESPACE, "icon/" + material.getKey().getKey())))
                .append(Component.space());
    }

    public boolean hasIcon(Material material) {
        return this.icons.contains(material.getKey().getKey());
    }
}
