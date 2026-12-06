package de.fel1x.teamcrimx.forceitembattle.timer;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;

/**
 * The round. Counts down, checks the inventories once per second and ends the round when the time is up.
 */
public class InGameTimer extends GameTimer<ForceItemBattle, Gamestate> {

    private int remaining;

    public InGameTimer(ForceItemBattle plugin, int seconds) {
        super(plugin, Gamestate.INGAME);
        this.remaining = Math.max(1, seconds);
    }

    @Override
    protected void tick() {
        if (this.remaining <= 0) {
            this.plugin.finish();
            return;
        }

        // safety net for every way of obtaining an item that no listener covers
        this.plugin.getItemTracker().checkAll();

        Component time = Messages.join(NamedTextColor.WHITE, "Verbleibende Zeit", Component.text(" ● ", NamedTextColor.DARK_GRAY),
                Messages.hl(format(this.remaining)));
        Bukkit.getOnlinePlayers().forEach(player -> player.sendActionBar(time));
        this.plugin.getScoreboardHandler().updateTime(this.remaining);

        switch (this.remaining) {
            case 1800, 600, 300, 60 -> Bukkit.broadcast(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Die Runde endet in ",
                    Messages.hl(this.remaining == 60 ? "einer Minute" : this.remaining / 60 + " Minuten")));
            case 30, 10, 5, 4, 3, 2, 1 -> {
                Bukkit.broadcast(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Die Runde endet in ", seconds(this.remaining)));
                playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1.5f);
            }
            default -> {
            }
        }
        this.remaining--;
    }

    public int getRemaining() {
        return this.remaining;
    }

    public static String format(int seconds) {
        int hours = seconds / 3600;
        return hours > 0 ? String.format("%d:%02d:%02d", hours, seconds / 60 % 60, seconds % 60)
                : String.format("%02d:%02d", seconds / 60, seconds % 60);
    }
}
