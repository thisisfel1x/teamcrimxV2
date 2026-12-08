package de.fel1x.teamcrimx.cloud.proxy;

import com.velocitypowered.api.event.PostOrder;
import com.velocitypowered.api.event.ResultedEvent;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.connection.LoginEvent;
import com.velocitypowered.api.event.connection.PostLoginEvent;
import com.velocitypowered.api.event.player.KickedFromServerEvent;
import com.velocitypowered.api.event.player.PlayerChooseInitialServerEvent;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.event.proxy.ProxyPingEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import com.velocitypowered.api.proxy.server.ServerPing;
import de.fel1x.teamcrimx.cloud.protocol.Packet;
import de.fel1x.teamcrimx.cloud.protocol.PlayerSnapshot;
import net.kyori.adventure.text.Component;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Login, lobby choice, fallback, maintenance, server list ping and the player events for the hub */
final class ConnectionListener {

    private final CrimxProxy plugin;
    /** players announced to the hub, only they are reported as gone */
    private final Set<UUID> announced = ConcurrentHashMap.newKeySet();

    ConnectionListener(CrimxProxy plugin) {
        this.plugin = plugin;
    }

    @Subscribe(order = PostOrder.EARLY)
    public void onLogin(LoginEvent event) {
        if (!event.getResult().isAllowed()) {
            return;
        }
        Player player = event.getPlayer();
        if (!this.plugin.isWelcomed()) {
            event.setResult(ResultedEvent.ComponentResult.denied(ProxyConfig.render(this.plugin.config().notConnected())));
        } else if (this.plugin.isMaintenance() && !player.hasPermission(CrimxProxy.BYPASS_PERMISSION)) {
            event.setResult(ResultedEvent.ComponentResult.denied(ProxyConfig.render(this.plugin.config().maintenance())));
        }
    }

    @Subscribe
    public void onPostLogin(PostLoginEvent event) {
        Player player = event.getPlayer();
        long now = System.currentTimeMillis();
        this.plugin.joinedAt().put(player.getUniqueId(), now);
        this.announced.add(player.getUniqueId());
        this.plugin.report(new Packet.PlayerConnected(new PlayerSnapshot(player.getUniqueId(), player.getUsername(),
                this.plugin.name(), null, null, now)));
    }

    @Subscribe
    public void onChooseInitialServer(PlayerChooseInitialServerEvent event) {
        Optional<RegisteredServer> lobby = this.plugin.findLobby(event.getPlayer(), null);
        if (lobby.isPresent()) {
            event.setInitialServer(lobby.get());
        } else {
            event.setInitialServer(null);
            event.getPlayer().disconnect(ProxyConfig.render(this.plugin.config().noLobby()));
        }
    }

    @Subscribe
    public void onPreConnect(ServerPreConnectEvent event) {
        RegisteredServer target = event.getResult().getServer().orElse(null);
        if (target == null || event.getPlayer().hasPermission(CrimxProxy.BYPASS_PERMISSION)) {
            return;
        }
        if (this.plugin.isInMaintenance(this.plugin.taskOf(target.getServerInfo().getName()))) {
            event.setResult(ServerPreConnectEvent.ServerResult.denied());
            event.getPlayer().sendMessage(ProxyConfig.render(this.plugin.config().maintenanceTask()));
        }
    }

    @Subscribe
    public void onPostConnect(ServerPostConnectEvent event) {
        Player player = event.getPlayer();
        player.getCurrentServer().ifPresent(connection -> this.plugin.report(
                new Packet.PlayerSwitched(player.getUniqueId(), connection.getServerInfo().getName(), null)));
    }

    // a server kicked the player (or went down): back to a lobby instead of off the network
    @Subscribe
    public void onKicked(KickedFromServerEvent event) {
        if (this.plugin.proxy().isShuttingDown()) {
            return;
        }
        Player player = event.getPlayer();
        Component reason = event.getServerKickReason().orElse(Component.empty());
        if (event.kickedDuringServerConnect() && player.getCurrentServer().isPresent()) {
            // joining another server failed, the player stays where they are
            event.setResult(KickedFromServerEvent.Notify.create(reason));
            return;
        }
        Optional<RegisteredServer> lobby = this.plugin.findLobby(player, event.getServer().getServerInfo().getName());
        if (lobby.isPresent()) {
            event.setResult(KickedFromServerEvent.RedirectPlayer.create(lobby.get(), reason));
        } else {
            event.setResult(KickedFromServerEvent.DisconnectPlayer.create(
                    reason.equals(Component.empty()) ? ProxyConfig.render(this.plugin.config().noLobby()) : reason));
        }
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent event) {
        UUID uniqueId = event.getPlayer().getUniqueId();
        this.plugin.joinedAt().remove(uniqueId);
        if (this.announced.remove(uniqueId)) {
            this.plugin.report(new Packet.PlayerDisconnected(uniqueId));
        }
    }

    @Subscribe
    public void onPing(ProxyPingEvent event) {
        ProxyConfig config = this.plugin.config();
        ServerPing.Builder ping = event.getPing().asBuilder()
                .onlinePlayers(this.plugin.networkPlayerCount())
                .maximumPlayers(config.maxPlayers())
                .clearSamplePlayers();
        if (this.plugin.isMaintenance()) {
            ping.description(ProxyConfig.render(config.maintenanceMotd()));
            // an unknown protocol makes the client show the text instead of the player count
            ping.version(new ServerPing.Version(-1, config.maintenanceVersion()));
        } else {
            ping.description(ProxyConfig.render(config.motd()));
        }
        event.setPing(ping.build());
    }
}
