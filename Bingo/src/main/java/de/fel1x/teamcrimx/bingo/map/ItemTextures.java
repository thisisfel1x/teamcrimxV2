package de.fel1x.teamcrimx.bingo.map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.fel1x.teamcrimx.bingo.item.BingoItem;
import de.fel1x.teamcrimx.bingo.item.ItemPool;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 16x16 icons of all items of the {@link ItemPool}, drawn on the bingo card.
 * <p>
 * The textures belong to Mojang and are not shipped with the plugin. On the first start the
 * official client jar of the running Minecraft version is downloaded from Mojang, the needed
 * textures are extracted into {@code plugins/Bingo/textures/<version>/} and the jar is deleted
 * again. Later starts only read the cache - copy that folder into the template of the task so
 * game servers never download anything. Items without texture are drawn as text.
 */
public final class ItemTextures {

    private static final String MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    /** Where block items take their icon from, in this order */
    private static final List<String> CANDIDATES = List.of("item/%s", "block/%s", "block/%s_top", "block/%s_side",
            "block/%s_front", "block/%s_0", "item/%s_00");

    private final Plugin plugin;
    private final Path cache;
    private final boolean download;
    private final Map<Material, BufferedImage> icons = new ConcurrentHashMap<>();

    public ItemTextures(Plugin plugin, boolean download) {
        this.plugin = plugin;
        this.cache = plugin.getDataFolder().toPath().resolve("textures").resolve(Bukkit.getMinecraftVersion());
        this.download = download;
    }

    /**
     * @return the icon of the material or {@code null} if there is none
     */
    public @Nullable BufferedImage get(Material material) {
        return this.icons.get(material);
    }

    /**
     * Loads the icons off the main thread (downloading them first if necessary).
     */
    public void loadAsync() {
        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            try {
                if (this.download && this.missingTextures() > 0) {
                    this.downloadTextures();
                }
                this.readCache();
                this.plugin.getLogger().info("Loaded " + this.icons.size() + " item textures for the bingo map");
            } catch (Exception exception) {
                this.plugin.getLogger().log(Level.WARNING, "Item textures could not be loaded - the bingo map shows names only", exception);
            }
        });
    }

    private long missingTextures() {
        return ItemPool.items().stream().map(BingoItem::material)
                .filter(material -> !Files.exists(this.cacheFile(material))).count();
    }

    private Path cacheFile(Material material) {
        return this.cache.resolve(material.getKey().getKey() + ".png");
    }

    private void readCache() throws IOException {
        for (BingoItem item : ItemPool.items()) {
            Path file = this.cacheFile(item.material());
            if (!Files.exists(file)) {
                continue;
            }
            BufferedImage image = ImageIO.read(file.toFile());
            if (image != null) {
                // animated textures are vertical strips - the first frame is enough
                int size = Math.min(image.getWidth(), image.getHeight());
                this.icons.put(item.material(), image.getSubimage(0, 0, size, size));
            }
        }
    }

    private void downloadTextures() throws IOException, InterruptedException {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL).build();

        String clientUrl = this.findClientUrl(client);
        if (clientUrl == null) {
            this.plugin.getLogger().warning("Minecraft " + Bukkit.getMinecraftVersion() + " not found in the Mojang version manifest");
            return;
        }

        Files.createDirectories(this.cache);
        Path jar = Files.createTempFile(this.plugin.getDataFolder().toPath(), "client", ".jar");
        try {
            this.plugin.getLogger().info("Downloading Minecraft client textures (one time)...");
            client.send(HttpRequest.newBuilder(URI.create(clientUrl)).build(), HttpResponse.BodyHandlers.ofFile(jar));

            try (ZipFile zip = new ZipFile(jar.toFile())) {
                for (BingoItem item : ItemPool.items()) {
                    String key = item.material().getKey().getKey();
                    for (String candidate : CANDIDATES) {
                        ZipEntry entry = zip.getEntry("assets/minecraft/textures/" + candidate.formatted(key) + ".png");
                        if (entry != null) {
                            try (InputStream input = zip.getInputStream(entry)) {
                                Files.copy(input, this.cacheFile(item.material()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                            }
                            break;
                        }
                    }
                }
            }
        } finally {
            Files.deleteIfExists(jar);
        }
    }

    private @Nullable String findClientUrl(HttpClient client) throws IOException, InterruptedException {
        JsonObject manifest = this.getJson(client, MANIFEST);
        String version = Bukkit.getMinecraftVersion();
        for (JsonElement element : manifest.getAsJsonArray("versions")) {
            JsonObject entry = element.getAsJsonObject();
            if (entry.get("id").getAsString().equals(version)) {
                JsonObject details = this.getJson(client, entry.get("url").getAsString());
                return details.getAsJsonObject("downloads").getAsJsonObject("client").get("url").getAsString();
            }
        }
        return null;
    }

    private JsonObject getJson(HttpClient client, String url) throws IOException, InterruptedException {
        HttpResponse<String> response = client.send(HttpRequest.newBuilder(URI.create(url)).build(),
                HttpResponse.BodyHandlers.ofString());
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }
}
