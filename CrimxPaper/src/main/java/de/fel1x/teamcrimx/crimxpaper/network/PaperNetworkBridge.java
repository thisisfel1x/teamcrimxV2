package de.fel1x.teamcrimx.crimxpaper.network;

import de.fel1x.teamcrimx.crimxapi.network.CloudNetBridge;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.rank.RankService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * CloudNet bridge with shortcuts for players who are on this server: messages are delivered
 * directly and names carry the rank prefix from LuckPerms.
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

    @Override
    public Component getDisplayName(UUID uniqueId) {
        String name = this.getName(uniqueId);
        RankService ranks = CrimxPaper.getInstance().getRankService();
        if (ranks == null || name == null) {
            return super.getDisplayName(uniqueId);
        }
        return ranks.getDisplayName(uniqueId, name);
    }
}
