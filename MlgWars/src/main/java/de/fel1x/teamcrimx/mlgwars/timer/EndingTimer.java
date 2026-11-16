package de.fel1x.teamcrimx.mlgwars.timer;

import de.dytanic.cloudnet.driver.CloudNetDriver;
import de.dytanic.cloudnet.driver.service.ServiceInfoSnapshot;
import de.dytanic.cloudnet.ext.bridge.BridgeServiceProperty;
import de.dytanic.cloudnet.ext.bridge.player.IPlayerManager;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The round is over: everybody is sent back to a lobby, then the server stops and CloudNet
 * replaces it with a fresh one.
 */
public class EndingTimer extends GameTimer {

    /** Seconds the server waits for the proxy to move the players before it kicks the rest */
    private static final int GRACE_SECONDS = 5;

    private int countdown = 20;

    public EndingTimer(MlgWars mlgWars) {
        super(mlgWars, Gamestate.ENDING, 20L);
    }

    @Override
    protected void tick() {
        switch (this.countdown) {
            case 20, 10, 5, 4, 3, 2, 1 -> {
                Bukkit.broadcast(Messages.error(Prefix.MLGWARS, "Der Server startet in ", seconds(this.countdown), " neu"));
                playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 1.5f);
            }
            case 0 -> {
                Bukkit.broadcast(Messages.error(Prefix.MLGWARS, "Der Server startet neu"));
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

    // the lobby lookup is a blocking CloudNet request - never on the main thread
    private void sendPlayersToLobby() {
        List<UUID> players = Bukkit.getOnlinePlayers().stream().map(Player::getUniqueId).toList();
        String lobbyTask = this.mlgWars.getConfig().getString("lobby-task", "Lobby");

        Bukkit.getScheduler().runTaskAsynchronously(this.mlgWars, () -> {
            IPlayerManager playerManager = CloudNetDriver.getInstance().getServicesRegistry()
                    .getFirstService(IPlayerManager.class);
            List<ServiceInfoSnapshot> lobbies = CloudNetDriver.getInstance().getCloudServiceProvider()
                    .getCloudServices(lobbyTask).stream()
                    .filter(service -> service.getProperty(BridgeServiceProperty.IS_ONLINE).orElse(false)
                            && !service.getProperty(BridgeServiceProperty.IS_FULL).orElse(true))
                    .toList();

            for (UUID uniqueId : players) {
                if (lobbies.isEmpty()) {
                    playerManager.getPlayerExecutor(uniqueId).connectToFallback();
                } else {
                    playerManager.getPlayerExecutor(uniqueId)
                            .connect(lobbies.get(ThreadLocalRandom.current().nextInt(lobbies.size())).getName());
                }
            }
        });
    }
}
