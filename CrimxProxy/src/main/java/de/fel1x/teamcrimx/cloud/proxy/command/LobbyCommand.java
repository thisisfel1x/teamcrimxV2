package de.fel1x.teamcrimx.cloud.proxy.command;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import de.fel1x.teamcrimx.cloud.proxy.CrimxProxy;
import de.fel1x.teamcrimx.cloud.proxy.ProxyConfig;
import de.fel1x.teamcrimx.cloud.proxy.Texts;

import java.util.Optional;

/** {@code /hub}, {@code /lobby}, {@code /l} - to the emptiest lobby */
public final class LobbyCommand implements SimpleCommand {

    private final CrimxProxy plugin;

    public LobbyCommand(CrimxProxy plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(Invocation invocation) {
        if (!(invocation.source() instanceof Player player)) {
            return;
        }
        String current = player.getCurrentServer().map(connection -> connection.getServerInfo().getName()).orElse(null);
        if (current != null && this.plugin.isLobby(current)) {
            player.sendMessage(Texts.error("Du bist bereits in einer Lobby"));
            return;
        }
        Optional<RegisteredServer> lobby = this.plugin.findLobby(player, current);
        if (lobby.isEmpty()) {
            player.sendMessage(ProxyConfig.render(this.plugin.config().noLobby()));
            return;
        }
        player.createConnectionRequest(lobby.get()).fireAndForget();
    }
}
