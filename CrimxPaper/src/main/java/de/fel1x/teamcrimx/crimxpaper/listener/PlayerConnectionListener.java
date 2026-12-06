package de.fel1x.teamcrimx.crimxpaper.listener;

import com.destroystokyo.paper.profile.ProfileProperty;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.nick.Nick;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps the user document up to date and loads / unloads the per player caches.
 */
public class PlayerConnectionListener implements Listener {

    private final CrimxPaper plugin;
    private final CrimxAPI api = CrimxAPI.get();
    private final Map<UUID, Long> joinTimes = new ConcurrentHashMap<>();

    public PlayerConnectionListener(CrimxPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void on(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uniqueId = player.getUniqueId();
        this.joinTimes.put(uniqueId, System.currentTimeMillis());

        // a nicked player is stored with the real name and skin
        Nick nick = this.plugin.getNickManager().get(uniqueId);
        String name = nick != null ? nick.realName() : player.getName();
        // read the skin on the main thread, write it off the main thread
        ProfileProperty textures = nick != null ? nick.realTextures() : player.getPlayerProfile().getProperties().stream()
                .filter(property -> property.getName().equals("textures")).findFirst().orElse(null);
        String texture = textures != null ? textures.getValue() : null;
        String signature = textures != null ? textures.getSignature() : null;

        Tasks.async(() -> {
            this.api.friends().ensureExists(uniqueId);
            return this.api.users().loadOrCreate(uniqueId, name, texture, signature);
        }, firstJoin -> {
            if (firstJoin && player.isOnline()) {
                player.sendMessage(Messages.info(Prefix.NETWORK, "Willkommen auf ", Messages.hl("teamcrimx.de"),
                        "! Deine Nutzerdaten wurden angelegt"));
            }
        });

        this.plugin.getRankService().apply(player);
        this.plugin.getCosmeticManager().load(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void on(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uniqueId = player.getUniqueId();
        this.plugin.getCosmeticManager().unload(player);
        this.plugin.getRankService().remove(player);

        Long joined = this.joinTimes.remove(uniqueId);
        if (joined != null) {
            long played = System.currentTimeMillis() - joined;
            Tasks.async(() -> this.api.users().addOnlineTime(uniqueId, played));
        }
    }
}
