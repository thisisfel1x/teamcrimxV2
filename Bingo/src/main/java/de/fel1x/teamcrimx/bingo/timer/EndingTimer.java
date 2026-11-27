package de.fel1x.teamcrimx.bingo.timer;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.network.NetworkBridge;
import de.fel1x.teamcrimx.crimxapi.network.ServerInfo;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The round is over: everybody is sent back to a lobby, then the server stops.
 */
public class EndingTimer extends GameTimer {

    private static final int GRACE_SECONDS = 5;

    private int countdown = 20;

    public EndingTimer(Bingo bingo) {
        super(bingo, Gamestate.ENDING);
    }

    @Override
    protected void tick() {
        switch (this.countdown) {
            case 20, 10, 5, 4, 3, 2, 1 -> {
                Bukkit.broadcast(Messages.error(Prefix.BINGO, "Der Server stoppt in ", seconds(this.countdown)));
                playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1.5f);
            }
            case 0 -> {
                Bukkit.broadcast(Messages.error(Prefix.BINGO, "Der Server stoppt"));
                this.sendPlayersToLobby();
            }
            default -> {
            }
        }

        if (this.countdown < 0 && (Bukkit.getOnlinePlayers().isEmpty() || this.countdown <= -GRACE_SECONDS)) {
            Bukkit.getOnlinePlayers().forEach(player -> player.kick(Component.text("Der Server startet neu")));
            Bukkit.getServer().shutdown();
            return;
        }
        this.countdown--;
    }

    private void sendPlayersToLobby() {
        List<UUID> players = Bukkit.getOnlinePlayers().stream().map(Player::getUniqueId).toList();
        String lobbyTask = this.bingo.getConfig().getString("lobby-task", "Lobby");

        Bukkit.getScheduler().runTaskAsynchronously(this.bingo, () -> {
            NetworkBridge network = CrimxAPI.get().network();
            List<ServerInfo> lobbies = network.getServers().stream()
                    .filter(server -> server.task().equalsIgnoreCase(lobbyTask) && server.online() && server.freeSlots() > 0)
                    .toList();
            for (UUID uniqueId : players) {
                if (lobbies.isEmpty()) {
                    network.connectToFallback(uniqueId);
                } else {
                    network.connect(uniqueId, lobbies.get(ThreadLocalRandom.current().nextInt(lobbies.size())).name());
                }
            }
        });
    }
}
