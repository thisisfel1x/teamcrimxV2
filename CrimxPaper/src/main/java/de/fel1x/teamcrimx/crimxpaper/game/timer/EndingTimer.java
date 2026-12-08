package de.fel1x.teamcrimx.crimxpaper.game.timer;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.LobbyTransfer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * The round is over: after a countdown everybody is sent to a lobby, then the server stops and
 * CrimxCloud replaces it with a fresh one.
 */
public class EndingTimer<P extends Plugin, S> extends GameTimer<P, S> {

    /** seconds the server waits for the proxy to move the players before it kicks the rest */
    private static final int GRACE_SECONDS = 5;

    private final Component prefix;
    private final String lobbyTask;
    private int countdown = 20;

    public EndingTimer(P plugin, S gamestate, Component prefix, String lobbyTask) {
        super(plugin, gamestate);
        this.prefix = prefix;
        this.lobbyTask = lobbyTask;
    }

    @Override
    protected void tick() {
        switch (this.countdown) {
            case 20, 10, 5, 4, 3, 2, 1 -> {
                Bukkit.broadcast(Messages.error(this.prefix, "Der Server startet in ", seconds(this.countdown), " neu"));
                playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1.5f);
            }
            case 0 -> {
                Bukkit.broadcast(Messages.error(this.prefix, "Der Server startet neu"));
                LobbyTransfer.send(Bukkit.getOnlinePlayers().stream().map(Player::getUniqueId).toList(), this.lobbyTask);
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
}
