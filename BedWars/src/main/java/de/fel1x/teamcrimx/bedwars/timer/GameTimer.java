package de.fel1x.teamcrimx.bedwars.timer;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

/**
 * One phase of the game. Exactly one timer is active at a time ({@link BedWars#startTimer});
 * starting a timer switches the game state and runs {@link #tick()} once per second.
 */
public abstract class GameTimer {

    protected final BedWars bedWars;
    private final Gamestate gamestate;
    private BukkitTask task;

    protected GameTimer(BedWars bedWars, Gamestate gamestate) {
        this.bedWars = bedWars;
        this.gamestate = gamestate;
    }

    public Gamestate getGamestate() {
        return this.gamestate;
    }

    public final void start() {
        this.onStart();
        if (this.bedWars.getTimer() == this) {
            this.task = Bukkit.getScheduler().runTaskTimer(this.bedWars, this::tick, 0L, 20L);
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

    protected void tick() {
    }

    protected static void playSound(org.bukkit.Sound sound, float pitch) {
        Bukkit.getServer().playSound(Sound.sound(sound, Sound.Source.MASTER, 1f, pitch));
    }

    /** {@code einer Sekunde} / {@code 5 Sekunden}, highlighted */
    protected static Component seconds(int seconds) {
        return Messages.hl(seconds == 1 ? "einer Sekunde" : seconds + " Sekunden");
    }
}
