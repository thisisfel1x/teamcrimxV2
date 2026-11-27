package de.fel1x.teamcrimx.mlgwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import org.bukkit.Bukkit;

/**
 * Waiting for enough players.
 */
public class IdleTimer extends GameTimer<MlgWars, Gamestate> {

    public IdleTimer(MlgWars mlgWars) {
        super(mlgWars, Gamestate.IDLE, 15 * 20L);
    }

    @Override
    protected void tick() {
        int needed = this.plugin.getMinPlayers() - this.plugin.getData().getPlayers().size();
        if (needed <= 0 || Bukkit.getOnlinePlayers().isEmpty()) {
            return;
        }
        Bukkit.broadcast(Messages.info(Prefix.MLGWARS, "Warten auf ",
                Messages.hl(needed == 1 ? "einen" : String.valueOf(needed)),
                needed == 1 ? " weiteren Spieler" : " weitere Spieler"));
    }
}
