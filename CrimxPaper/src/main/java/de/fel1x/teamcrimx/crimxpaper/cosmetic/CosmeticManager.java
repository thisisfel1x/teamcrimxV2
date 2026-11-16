package de.fel1x.teamcrimx.crimxpaper.cosmetic;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.cosmetic.CosmeticCategory;
import de.fel1x.teamcrimx.crimxapi.cosmetic.CosmeticData;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps track of the cosmetics of all online players: what they own (cached, so inventories
 * never query the database while rendering) and which cosmetics are currently running.
 * Main thread only.
 */
public final class CosmeticManager {

    private final CrimxAPI api = CrimxAPI.get();

    private final Map<UUID, Set<String>> owned = new HashMap<>();
    private final Map<UUID, Map<CosmeticCategory, CosmeticRegistry>> selected = new HashMap<>();
    private final Map<UUID, Map<CosmeticCategory, BaseCosmetic>> active = new HashMap<>();

    /** Cosmetics (except win animations, which never "run") are only shown if this is set */
    private boolean displayCosmetics;

    public boolean shouldDisplayCosmetics() {
        return this.displayCosmetics;
    }

    public void setDisplayCosmetics(boolean displayCosmetics) {
        this.displayCosmetics = displayCosmetics;
    }

    // ---------------------------------------------------------------- lifecycle

    /**
     * Loads the player's cosmetics from the database and starts the selected ones.
     */
    public void load(Player player) {
        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> this.api.cosmetics().load(uniqueId), data -> {
            if (player.isOnline()) {
                this.apply(player, data);
            }
        });
    }

    private void apply(Player player, CosmeticData data) {
        UUID uniqueId = player.getUniqueId();
        this.owned.put(uniqueId, new HashSet<>(data.owned()));

        Map<CosmeticCategory, CosmeticRegistry> selection = new EnumMap<>(CosmeticCategory.class);
        data.selected().forEach((category, id) -> {
            CosmeticRegistry cosmetic = CosmeticRegistry.byId(id);
            if (cosmetic != null && cosmetic.getCosmeticCategory() == category) {
                selection.put(category, cosmetic);
            }
        });
        this.selected.put(uniqueId, selection);

        if (this.displayCosmetics) {
            this.startSelected(player);
        }
    }

    /**
     * Forgets the player and stops everything that is running (nothing is written to the database).
     */
    public void unload(Player player) {
        this.stopActive(player);
        this.owned.remove(player.getUniqueId());
        this.selected.remove(player.getUniqueId());
    }

    // ---------------------------------------------------------------- state

    public boolean isLoaded(Player player) {
        return this.owned.containsKey(player.getUniqueId());
    }

    public boolean owns(Player player, CosmeticRegistry cosmetic) {
        Set<String> cosmetics = this.owned.get(player.getUniqueId());
        return cosmetics != null && cosmetics.contains(cosmetic.name());
    }

    public @Nullable CosmeticRegistry getSelected(Player player, CosmeticCategory category) {
        Map<CosmeticCategory, CosmeticRegistry> selection = this.selected.get(player.getUniqueId());
        return selection != null ? selection.get(category) : null;
    }

    public @Nullable BaseCosmetic getActive(Player player, CosmeticCategory category) {
        Map<CosmeticCategory, BaseCosmetic> running = this.active.get(player.getUniqueId());
        return running != null ? running.get(category) : null;
    }

    // ---------------------------------------------------------------- changes

    /**
     * Marks a cosmetic as owned (cache + database). Paying for it is up to the caller.
     */
    public void unlock(Player player, CosmeticRegistry cosmetic) {
        UUID uniqueId = player.getUniqueId();
        this.owned.computeIfAbsent(uniqueId, key -> new HashSet<>()).add(cosmetic.name());
        Tasks.async(() -> this.api.cosmetics().unlock(uniqueId, cosmetic.getCosmeticCategory(), cosmetic.name()));
    }

    /**
     * Selects a cosmetic, replaces the previous one of the same category and saves the choice.
     */
    public void select(Player player, CosmeticRegistry cosmetic) {
        UUID uniqueId = player.getUniqueId();
        CosmeticCategory category = cosmetic.getCosmeticCategory();

        this.stop(player, category);
        this.selected.computeIfAbsent(uniqueId, key -> new EnumMap<>(CosmeticCategory.class)).put(category, cosmetic);
        if (this.displayCosmetics) {
            this.start(player, cosmetic);
        }
        Tasks.async(() -> this.api.cosmetics().select(uniqueId, category, cosmetic.name()));
    }

    /**
     * Clears the selection of a category and saves the choice.
     */
    public void deselect(Player player, CosmeticCategory category) {
        UUID uniqueId = player.getUniqueId();
        this.stop(player, category);

        Map<CosmeticCategory, CosmeticRegistry> selection = this.selected.get(uniqueId);
        if (selection != null && selection.remove(category) != null) {
            Tasks.async(() -> this.api.cosmetics().select(uniqueId, category, null));
        }
    }

    /**
     * Starts all selected cosmetics which are not running yet, e.g. after a game ended.
     */
    public void startSelected(Player player) {
        Map<CosmeticCategory, CosmeticRegistry> selection = this.selected.get(player.getUniqueId());
        if (selection == null) {
            return;
        }
        selection.forEach((category, cosmetic) -> {
            if (this.getActive(player, category) == null) {
                this.start(player, cosmetic);
            }
        });
    }

    /**
     * Stops all running cosmetics but keeps the selection, e.g. when a game starts.
     */
    public void stopActive(Player player) {
        Map<CosmeticCategory, BaseCosmetic> running = this.active.remove(player.getUniqueId());
        if (running != null) {
            running.values().forEach(cosmetic -> cosmetic.stopCosmetic(player));
        }
    }

    /**
     * Plays the selected win animation of the player, if there is one.
     */
    public void playWinAnimation(Player player) {
        CosmeticRegistry cosmetic = this.getSelected(player, CosmeticCategory.WIN_ANIMATION);
        if (cosmetic != null && cosmetic.create(player) instanceof WinAnimationCosmetic animation) {
            animation.win();
        }
    }

    private void start(Player player, CosmeticRegistry cosmetic) {
        if (cosmetic.getCosmeticCategory() == CosmeticCategory.WIN_ANIMATION) {
            return; // only played on demand
        }
        BaseCosmetic instance = cosmetic.create(player);
        instance.startCosmetic(player);
        this.active.computeIfAbsent(player.getUniqueId(), key -> new EnumMap<>(CosmeticCategory.class))
                .put(cosmetic.getCosmeticCategory(), instance);
    }

    private void stop(Player player, CosmeticCategory category) {
        Map<CosmeticCategory, BaseCosmetic> running = this.active.get(player.getUniqueId());
        if (running == null) {
            return;
        }
        BaseCosmetic cosmetic = running.remove(category);
        if (cosmetic != null) {
            cosmetic.stopCosmetic(player);
        }
    }
}
