package de.fel1x.teamcrimx.keksturm.timer;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import org.bukkit.Bukkit;

/**
 * Waiting for enough players.
 */
public class IdleTimer extends GameTimer<Keksturm, Gamestate> {

    private int seconds;

    public IdleTimer(Keksturm plugin) {
        super(plugin, Gamestate.IDLE);
    }

    @Override
    protected void tick() {
        this.plugin.getLobbyTips().tick(this.plugin.getGame());
        if (this.seconds++ % 30 != 0) {
            return;
        }
        int needed = this.plugin.getMinPlayers() - this.plugin.getGame().getLobbyCount();
        if (needed > 0 && !Bukkit.getOnlinePlayers().isEmpty()) {
            Bukkit.broadcast(Messages.info(Keksturm.PREFIX, "Warten auf ", Messages.hl(needed == 1 ? "einen" : String.valueOf(needed)),
                    needed == 1 ? " weiteren Spieler" : " weitere Spieler"));
        }
    }
}
