package de.fel1x.teamcrimx.forceitembattle.timer;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import org.bukkit.Bukkit;

/**
 * Waiting for enough players.
 */
public class IdleTimer extends GameTimer<ForceItemBattle, Gamestate> {

    private int seconds;

    public IdleTimer(ForceItemBattle plugin) {
        super(plugin, Gamestate.IDLE);
    }

    @Override
    protected void tick() {
        if (this.seconds++ % 30 != 0) {
            return;
        }
        int needed = this.plugin.getMinPlayers() - this.plugin.getGame().getPlaying().size();
        if (needed > 0 && !Bukkit.getOnlinePlayers().isEmpty()) {
            Bukkit.broadcast(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Warten auf ",
                    Messages.hl(needed == 1 ? "einen" : String.valueOf(needed)),
                    needed == 1 ? " weiteren Spieler" : " weitere Spieler"));
        }
    }
}
