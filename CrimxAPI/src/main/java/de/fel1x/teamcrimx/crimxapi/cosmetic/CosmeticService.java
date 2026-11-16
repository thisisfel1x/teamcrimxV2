package de.fel1x.teamcrimx.crimxapi.cosmetic;

import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import org.bson.Document;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ownership and selection of cosmetics ({@code cosmetics} collection).
 * <pre>{@code
 * { _id, registry: { GADGETS: { FUN_GUN_GADGET: true } }, selectedGadgets: "FUN_GUN_GADGET" }
 * }</pre>
 */
public final class CosmeticService {

    private final MongoDB mongoDB;

    public CosmeticService(CrimxAPI api) {
        this.mongoDB = api.getMongoDB();
    }

    public CosmeticData load(UUID uniqueId) {
        Set<String> owned = new HashSet<>();
        Map<CosmeticCategory, String> selected = new EnumMap<>(CosmeticCategory.class);

        Document document = this.mongoDB.getDocument(uniqueId, MongoDBCollection.COSMETIC);
        if (document == null) {
            return new CosmeticData(owned, selected);
        }

        if (document.get("registry") instanceof Document registry) {
            for (Object category : registry.values()) {
                if (!(category instanceof Document cosmetics)) {
                    continue;
                }
                cosmetics.forEach((id, unlocked) -> {
                    if (Boolean.TRUE.equals(unlocked)) {
                        owned.add(id);
                    }
                });
            }
        }

        for (CosmeticCategory category : CosmeticCategory.values()) {
            if (document.get(category.getSelectedKey()) instanceof String id) {
                selected.put(category, id);
            }
        }
        return new CosmeticData(owned, selected);
    }

    public void unlock(UUID uniqueId, CosmeticCategory category, String cosmeticId) {
        this.mongoDB.upsert(uniqueId, MongoDBCollection.COSMETIC,
                Updates.set("registry." + category.name() + "." + cosmeticId, true));
    }

    /**
     * @param cosmeticId the selected cosmetic or {@code null} to clear the selection
     */
    public void select(UUID uniqueId, CosmeticCategory category, @Nullable String cosmeticId) {
        this.mongoDB.upsert(uniqueId, MongoDBCollection.COSMETIC, Updates.set(category.getSelectedKey(), cosmeticId));
    }
}
