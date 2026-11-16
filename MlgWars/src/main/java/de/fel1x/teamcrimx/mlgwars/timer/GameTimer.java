package de.fel1x.teamcrimx.mlgwars.timer;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

/**
 * One phase of the game. Exactly one timer is active at a time ({@link MlgWars#startTimer});
 * starting a timer switches the game state and runs {@link #tick()} once per period.
 */
public abstract class GameTimer {

    protected final MlgWars mlgWars;
    private final Gamestate gamestate;
    private final long periodTicks;
    private BukkitTask task;

    protected GameTimer(MlgWars mlgWars, Gamestate gamestate, long periodTicks) {
        this.mlgWars = mlgWars;
        this.gamestate = gamestate;
        this.periodTicks = periodTicks;
    }

    public final void start() {
        if (this.task != null) {
            return;
        }
        this.mlgWars.getGamestateHandler().setGamestate(this.gamestate);
        this.onStart();
        // onStart may already have switched to another timer
        if (this.mlgWars.getTimer() == this) {
            this.task = Bukkit.getScheduler().runTaskTimer(this.mlgWars, this::tick, 0L, this.periodTicks);
        }
    }

    public final void stop() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
        this.onStop();
    }

    protected void onStart() {
    }

    protected void onStop() {
    }

    protected abstract void tick();

    protected static void playSound(org.bukkit.Sound sound, float volume, float pitch) {
        Bukkit.getServer().playSound(Sound.sound(sound, Sound.Source.MASTER, volume, pitch));
    }

    /** {@code einer Sekunde} / {@code 5 Sekunden}, highlighted */
    protected static Component seconds(int seconds) {
        return Messages.hl(seconds == 1 ? "einer Sekunde" : seconds + " Sekunden");
    }
}
