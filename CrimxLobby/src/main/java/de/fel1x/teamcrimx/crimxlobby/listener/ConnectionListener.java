package de.fel1x.teamcrimx.crimxlobby.listener;

import de.dytanic.cloudnet.ext.cloudperms.bukkit.BukkitCloudNetCloudPermissionsPlugin;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class ConnectionListener implements Listener {

    private final CrimxLobby plugin;

    public ConnectionListener(CrimxLobby plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void on(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        event.joinMessage(null);

        this.plugin.getPlayers().handleJoin(player);
        BukkitCloudNetCloudPermissionsPlugin.getInstance().updateNameTags(player);
    }

    @EventHandler
    public void on(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        event.quitMessage(null);

        this.plugin.getConnectFour().handleQuit(player);
        this.plugin.getQuickJoin().handleQuit(player);
        this.plugin.getPlayers().handleQuit(player);
    }

    @EventHandler
    public void on(AsyncChatEvent event) {
        event.renderer((source, sourceDisplayName, message, viewer) -> Component.text()
                .append(sourceDisplayName)
                .append(Component.text(": ", NamedTextColor.DARK_GRAY))
                .append(message.colorIfAbsent(NamedTextColor.WHITE)).build());
    }
}
