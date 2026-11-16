package de.fel1x.teamcrimx.crimxpaper.network;

import de.fel1x.teamcrimx.crimxapi.network.CloudNetBridge;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * CloudNet bridge which delivers messages directly if the receiver is on this server and only
 * takes the detour over the proxy for players on other servers.
 */
public class PaperNetworkBridge extends CloudNetBridge {

    @Override
    public void sendMessage(UUID uniqueId, Component message) {
        Player player = Bukkit.getPlayer(uniqueId);
        if (player != null) {
            player.sendMessage(message);
            return;
        }
        super.sendMessage(uniqueId, message);
    }
}
