package de.fel1x.teamcrimx.crimxpaper.listener;

import de.dytanic.cloudnet.driver.CloudNetDriver;
import de.dytanic.cloudnet.driver.event.EventListener;
import de.dytanic.cloudnet.ext.bridge.event.BridgeProxyPlayerDisconnectEvent;
import de.dytanic.cloudnet.ext.bridge.event.BridgeProxyPlayerLoginSuccessEvent;
import de.dytanic.cloudnet.ext.bridge.event.BridgeProxyPlayerServerSwitchEvent;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.event.FriendStatusEvent;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import org.bukkit.Bukkit;

import java.util.UUID;

/**
 * Reacts to network wide player events. CloudNet delivers them to every service, so everything
 * which must only happen once is guarded inside the services (see {@code MongoDB#tryClaim}).
 */
public class CloudNetListener {

    private final CrimxPaper plugin;
    private final CrimxAPI api = CrimxAPI.get();

    public CloudNetListener(CrimxPaper plugin) {
        this.plugin = plugin;
        CloudNetDriver.getInstance().getEventManager().registerListener(this);
    }

    public void unregister() {
        CloudNetDriver.getInstance().getEventManager().unregisterListener(this);
    }

    @EventListener
    public void on(BridgeProxyPlayerLoginSuccessEvent event) {
        UUID uniqueId = event.getNetworkConnectionInfo().getUniqueId();
        // give the proxy a moment to connect the player to their first server
        Bukkit.getScheduler().runTaskLaterAsynchronously(this.plugin, () -> {
            this.api.friends().ensureExists(uniqueId);
            this.api.friends().handleNetworkJoin(uniqueId);
            Tasks.sync(() -> Bukkit.getPluginManager().callEvent(new FriendStatusEvent(uniqueId, true)));
        }, 30L);
    }

    @EventListener
    public void on(BridgeProxyPlayerDisconnectEvent event) {
        UUID uniqueId = event.getNetworkConnectionInfo().getUniqueId();
        Tasks.async(() -> {
            this.api.friends().handleNetworkQuit(uniqueId);
            this.api.parties().handleNetworkQuit(uniqueId);
            Tasks.sync(() -> Bukkit.getPluginManager().callEvent(new FriendStatusEvent(uniqueId, false)));
        });
    }

    @EventListener
    public void on(BridgeProxyPlayerServerSwitchEvent event) {
        // only the service the leader arrived on moves the party - and only into game servers
        String target = event.getNetworkServiceInfo().getServerName();
        if (!target.equalsIgnoreCase(this.api.network().getCurrentServerName())
                || this.plugin.isLobbyTask(event.getNetworkServiceInfo().getTaskName())) {
            return;
        }

        UUID uniqueId = event.getNetworkConnectionInfo().getUniqueId();
        Tasks.async(() -> this.api.parties().followLeader(uniqueId, target));
    }
}
