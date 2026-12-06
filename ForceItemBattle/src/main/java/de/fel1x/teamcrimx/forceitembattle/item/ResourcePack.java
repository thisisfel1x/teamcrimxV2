package de.fel1x.teamcrimx.forceitembattle.item;

import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * The resource pack with the item icons ({@code resource-pack} in the config). It is built from the icons the
 * standalone plugin rendered and hosted with its GitHub release; the icon list of exactly that pack is bundled
 * as {@code resourcepack/icons.txt}.
 */
public final class ResourcePack {

    private final boolean required;
    private final @Nullable ResourcePackInfo info;

    public ResourcePack(@Nullable ConfigurationSection config, Logger logger) {
        this.required = config == null || config.getBoolean("required", true);
        if (config == null || !config.getBoolean("enabled", true)) {
            this.info = null;
            logger.info("Resource pack is disabled, items are shown without icons");
            return;
        }

        String url = config.getString("url", "").trim();
        String hash = config.getString("sha1", "").trim().toLowerCase(Locale.ROOT);
        if (!hash.isEmpty() && !hash.matches("[0-9a-f]{40}")) {
            logger.warning("resource-pack.sha1 is not a valid SHA-1 hash (40 hex characters) and is ignored");
            hash = "";
        }
        if (hash.isEmpty()) {
            logger.warning("resource-pack.sha1 is not set: clients cannot cache the pack and may not notice updates");
        }
        this.info = createInfo(url, hash, logger);
        if (this.info != null) {
            logger.info("Resource pack: " + url);
        }
    }

    private static @Nullable ResourcePackInfo createInfo(String url, String hash, Logger logger) {
        if (url.isEmpty()) {
            logger.warning("resource-pack.url is empty, items are shown without icons");
            return null;
        }
        try {
            URI uri = URI.create(url);
            // stable per pack version: the client keeps a cached copy and replaces it when the pack changes
            UUID id = UUID.nameUUIDFromBytes((url + '#' + hash).getBytes(StandardCharsets.UTF_8));
            return ResourcePackInfo.resourcePackInfo(id, uri, hash);
        } catch (IllegalArgumentException exception) {
            logger.warning("resource-pack.url is not a valid URL: " + url);
            return null;
        }
    }

    public void sendTo(Player player) {
        if (this.info == null) {
            return;
        }
        player.sendResourcePacks(ResourcePackRequest.resourcePackRequest()
                .packs(this.info)
                .replace(true)
                .required(this.required)
                .prompt(Component.text("Dieses Pack wird für die Item-Icons benötigt", NamedTextColor.GRAY))
                .build());
    }

    /** @return {@code true} if players receive the pack (and item icons can be shown) */
    public boolean isEnabled() {
        return this.info != null;
    }
}
