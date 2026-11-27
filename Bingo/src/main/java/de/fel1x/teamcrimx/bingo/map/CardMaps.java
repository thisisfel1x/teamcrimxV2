package de.fel1x.teamcrimx.bingo.map;

import de.fel1x.teamcrimx.bingo.item.BingoCard;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * One map per team which shows the team's bingo card. Players carry it in their hotbar; holding
 * it shows the card without opening an inventory.
 */
public final class CardMaps {

    private final NamespacedKey key;
    private final ItemTextures textures;
    private final Map<Integer, CardRenderer> renderers = new HashMap<>();
    private final Map<Integer, ItemStack> items = new HashMap<>();

    public CardMaps(Plugin plugin, ItemTextures textures) {
        this.key = new NamespacedKey(plugin, "bingo-card");
        this.textures = textures;
    }

    /**
     * Creates the maps of all teams for the given card.
     */
    public void create(World world, Iterable<BingoTeam> teams, BingoCard card) {
        for (BingoTeam team : teams) {
            MapView view = Bukkit.createMap(world);
            view.getRenderers().forEach(view::removeRenderer);
            view.setTrackingPosition(false);
            view.setUnlimitedTracking(false);
            view.setLocked(true);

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
        return item != null && item.getType() == Material.FILLED_MAP && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(this.key, PersistentDataType.BYTE);
    }
}
