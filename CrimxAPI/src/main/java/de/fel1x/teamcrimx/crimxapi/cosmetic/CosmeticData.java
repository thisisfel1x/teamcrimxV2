package de.fel1x.teamcrimx.crimxapi.cosmetic;

import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;

/**
 * What a player owns and has selected. Cosmetics are identified by their registry name
 * (e.g. {@code FUN_GUN_GADGET}); the platform module maps those ids to implementations.
 *
 * @param owned    ids of all unlocked cosmetics
 * @param selected selected cosmetic id per category, categories without a selection are missing
 */
public record CosmeticData(Set<String> owned, Map<CosmeticCategory, String> selected) {

    public boolean owns(String cosmeticId) {
        return this.owned.contains(cosmeticId);
    }

    public @Nullable String selected(CosmeticCategory category) {
        return this.selected.get(category);
    }
}
