package de.fel1x.teamcrimx.crimxlobby.listener;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.clan.Clan;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.player.LobbyPlayer;
import de.fel1x.teamcrimx.crimxpaper.event.ClanUpdateEvent;
import de.fel1x.teamcrimx.crimxpaper.event.FriendStatusEvent;
import de.fel1x.teamcrimx.crimxpaper.event.PlayerCoinsChangeEvent;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.List;
import java.util.UUID;

/**
 * Keeps the scoreboard values in sync with what happens on the network.
 */
public class UpdateListener implements Listener {

    private final CrimxLobby plugin;
    private final CrimxAPI api = CrimxAPI.get();

    public UpdateListener(CrimxLobby plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void on(PlayerCoinsChangeEvent event) {
        LobbyPlayer lobbyPlayer = this.plugin.getPlayers().get(event.getPlayer());
        lobbyPlayer.setCoins(event.getNewCoins());
        this.plugin.getLobbyScoreboard().updateCoins(event.getPlayer(), event.getNewCoins());
    }

    // a player joined or left the network: refresh the counter of everybody who is friends with them
    @EventHandler
    public void on(FriendStatusEvent event) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            LobbyPlayer lobbyPlayer = this.plugin.getPlayers().get(player);
            if (!lobbyPlayer.getFriends().contains(event.getUniqueId())) {
                continue;
            }

            List<UUID> friends = List.copyOf(lobbyPlayer.getFriends());
            Tasks.async(() -> (int) friends.stream().filter(this.api.network()::isOnline).count(), online -> {
                lobbyPlayer.setOnlineFriends(online);
                this.plugin.getLobbyScoreboard().updateFriends(player, online, friends.size());
            });
        }
    }

    @EventHandler
    public void on(ClanUpdateEvent event) {
        Player player = event.getPlayer();
        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> this.api.clans().getClanOf(uniqueId), (Clan clan) -> {
            String line = clan != null ? clan.members().size() + " Mitglieder [" + clan.tag() + "]" : null;
            this.plugin.getPlayers().get(player).setClanLine(line);
            this.plugin.getLobbyScoreboard().updateClan(player, line);
        });
    }
}
