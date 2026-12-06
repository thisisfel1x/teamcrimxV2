package de.fel1x.teamcrimx.bingo.map;

import de.fel1x.teamcrimx.bingo.item.BingoCard;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One map per team of a match which shows the team's bingo card. Players carry it in their
 * hotbar; holding it shows the card without opening an inventory. The maps go back to the
 * {@link MapPool} when the match is closed.
 */
public final class CardMaps {

    private final NamespacedKey key;
    private final ItemTextures textures;
    private final MapPool pool;
    private final Map<Integer, CardRenderer> renderers = new HashMap<>();
    private final Map<Integer, ItemStack> items = new HashMap<>();
    private final List<MapView> views = new ArrayList<>();

    public CardMaps(Plugin plugin, ItemTextures textures, MapPool pool) {
        this.key = cardKey(plugin);
        this.textures = textures;
        this.pool = pool;
    }

    /** @return the key which marks bingo cards in the persistent data container */
    public static NamespacedKey cardKey(Plugin plugin) {
        return new NamespacedKey(plugin, "bingo-card");
    }

    /**
     * Creates the maps of all teams for the given card.
     */
    public void create(World world, Iterable<BingoTeam> teams, BingoCard card) {
        this.release();
        for (BingoTeam team : teams) {
            MapView view = this.pool.acquire(world);
            this.views.add(view);

            CardRenderer renderer = new CardRenderer(team, this.textures);
            renderer.setCard(card);
            view.addRenderer(renderer);
            this.renderers.put(team.getId(), renderer);

            ItemStack item = new ItemBuilder(Material.FILLED_MAP)
                    .setName(Component.text().append(Messages.itemName("Bingo-Karte ", NamedTextColor.GREEN))
                            .append(team.getDisplayName()).build())
                    .setLore(Component.empty(), Messages.item("Halte die Karte in der Hand,", NamedTextColor.GRAY),
                            Messages.item("um deine Items zu sehen", NamedTextColor.GRAY))
                    .editMeta(meta -> {
                        ((MapMeta) meta).setMapView(view);
                        meta.getPersistentDataContainer().set(this.key, PersistentDataType.BYTE, (byte) 1);
                    })
                    .toItemStack();
            this.items.put(team.getId(), item);
        }
    }

    /**
     * Redraws the card of a team (after it found an item or the card changed).
     */
    public void refresh(BingoTeam team) {
        CardRenderer renderer = this.renderers.get(team.getId());
        if (renderer != null) {
            renderer.markDirty();
        }
    }

    public void setCard(BingoCard card) {
        this.renderers.values().forEach(renderer -> renderer.setCard(card));
    }

    public @Nullable ItemStack getItem(BingoTeam team) {
        ItemStack item = this.items.get(team.getId());
        return item != null ? item.clone() : null;
    }

    public boolean isCard(@Nullable ItemStack item) {
        return isCard(this.key, item);
    }

    public static boolean isCard(NamespacedKey key, @Nullable ItemStack item) {
        return item != null && item.getType() == Material.FILLED_MAP && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    /** Gives the maps back to the pool */
    public void release() {
        this.views.forEach(this.pool::release);
        this.views.clear();
        this.renderers.clear();
        this.items.clear();
    }
}
