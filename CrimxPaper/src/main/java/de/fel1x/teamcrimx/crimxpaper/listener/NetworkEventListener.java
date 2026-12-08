package de.fel1x.teamcrimx.crimxpaper.listener;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.network.NetworkListener;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.event.FriendStatusEvent;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchManager;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import org.bukkit.Bukkit;

import java.util.UUID;

/**
 * Reacts to network wide player events. The cloud delivers them to every server, so everything
 * which must only happen once is guarded inside the services (see {@code MongoDB#tryClaim}).
 */
public class NetworkEventListener implements NetworkListener {

    private final CrimxPaper plugin;
    private final CrimxAPI api = CrimxAPI.get();

    public NetworkEventListener(CrimxPaper plugin) {
        this.plugin = plugin;
        this.api.network().addListener(this);
    }

    public void unregister() {
        this.api.network().removeListener(this);
    }

    @Override
    public void onNetworkJoin(UUID uniqueId) {
        // give the proxy a moment to connect the player to their first server
        Bukkit.getScheduler().runTaskLaterAsynchronously(this.plugin, () -> {
            this.api.friends().ensureExists(uniqueId);
            this.api.friends().handleNetworkJoin(uniqueId);
            Tasks.sync(() -> Bukkit.getPluginManager().callEvent(new FriendStatusEvent(uniqueId, true)));
        }, 30L);
    }

    @Override
    public void onNetworkQuit(UUID uniqueId) {
        Tasks.async(() -> {
            this.api.friends().handleNetworkQuit(uniqueId);
            this.api.parties().handleNetworkQuit(uniqueId);
            Tasks.sync(() -> Bukkit.getPluginManager().callEvent(new FriendStatusEvent(uniqueId, false)));
        });
    }

    @Override
    public void onServerSwitch(UUID uniqueId, String serverName, String taskName) {
        // only the server the leader arrived on moves the party - and only into game servers
        if (!serverName.equalsIgnoreCase(this.api.network().getCurrentServerName()) || this.plugin.isLobbyTask(taskName)) {
            return;
        }
        // servers with matches move the party into the match of the leader themselves
        if (MatchManager.current() != null) {
            return;
        }
        Tasks.async(() -> this.api.parties().followLeader(uniqueId, serverName));
    }
}
