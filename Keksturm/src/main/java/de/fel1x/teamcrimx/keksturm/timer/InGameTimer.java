package de.fel1x.teamcrimx.keksturm.timer;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import org.bukkit.Bukkit;
import org.bukkit.Sound;

import java.util.Set;

/**
 * The round is running: counts down to the draw and updates the scoreboards once per second.
 */
public class InGameTimer extends GameTimer<Keksturm, Gamestate> {

    private static final Set<Integer> ANNOUNCED_MINUTES = Set.of(30, 15, 10, 5, 3, 2, 1);

    private int remaining;

    public InGameTimer(Keksturm plugin) {
        super(plugin, Gamestate.INGAME);
        this.remaining = plugin.getKtConfig().getMaxGameMinutes() * 60;
    }

    public int getRemaining() {
        return this.remaining;
    }

    @Override
    protected void tick() {
        this.plugin.getScoreboardHandler().update(this.remaining);
        if (this.remaining <= 0) {
            this.plugin.finish(null);
            return;
        }
        if (this.remaining % 60 == 0 && ANNOUNCED_MINUTES.contains(this.remaining / 60)) {
            int minutes = this.remaining / 60;
            Bukkit.broadcast(Messages.info(Keksturm.PREFIX, "Die Runde endet in ", Messages.hl(minutes == 1 ? "einer Minute" : minutes + " Minuten"),
                    " unentschieden"));
            playSound(Sound.BLOCK_NOTE_BLOCK_PLING, 1f);
        } else if (this.remaining <= 10) {
            Bukkit.broadcast(Messages.info(Keksturm.PREFIX, "Die Runde endet in ", seconds(this.remaining)));
        }
        this.remaining--;
    }

    public static String format(int seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }
}
