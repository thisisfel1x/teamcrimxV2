package de.fel1x.teamcrimx.forceitembattle.timer;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import org.bukkit.Bukkit;
import org.bukkit.Sound;

/**
 * Countdown until the round starts. In the last ten seconds the game duration is fixed; teams, votes and
 * settings are locked.
 */
public class LobbyTimer extends GameTimer<ForceItemBattle, Gamestate> {

    public static final int LOCK_SECONDS = 10;

    private final int length;
    private int countdown;

    public LobbyTimer(ForceItemBattle plugin, int countdown) {
        super(plugin, Gamestate.LOBBY);
        this.length = Math.max(1, countdown);
        this.countdown = countdown;
    }

    public int getCountdown() {
        return this.countdown;
    }

    public void shorten(int seconds) {
        this.countdown = Math.min(this.countdown, seconds);
    }

    @Override
    protected void tick() {
        switch (this.countdown) {
            case 60, 50, 40, 30, 20, 10, 5, 4, 3, 2, 1 -> {
                Bukkit.broadcast(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Die Runde startet in ", seconds(this.countdown)));
                playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1.5f);
            }
            case 0 -> {
                this.plugin.startRound();
                return;
            }
            default -> {
            }
        }

        if (this.countdown == LOCK_SECONDS) {
            this.plugin.fixDuration();
        }

        float progress = Math.min(1f, (float) this.countdown / this.length);
        Bukkit.getOnlinePlayers().forEach(player -> {
            player.setLevel(this.countdown);
            player.setExp(progress);
        });
        this.countdown--;
    }

    @Override
    protected void onStop() {
        Bukkit.getOnlinePlayers().forEach(player -> {
            player.setLevel(0);
            player.setExp(0);
        });
    }
}
