package de.fel1x.teamcrimx.keksturm.timer;

import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

/**
 * Runs every tick during the round: the apprentices and the machines every tick, upgrades, cookie
 * blocks and the cookie rain once per second.
 */
public final class GameLoop {

    private final Keksturm plugin;
    private @Nullable BukkitTask task;
    private long tick;

    public GameLoop(Keksturm plugin) {
        this.plugin = plugin;
    }

    public void start() {
        this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::run, 1L, 1L);
    }

    public void cancel() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
    }

    private void run() {
        if (this.plugin.getGamestate() != Gamestate.INGAME) {
            return;
        }
        KtGame game = this.plugin.getGame();
        this.tick++;
        this.plugin.getTowerBuilder().tick(game);
        // the tower builder may have ended the round
        if (this.plugin.getGamestate() != Gamestate.INGAME) {
            return;
        }
        this.plugin.getMachineManager().tick(game, this.tick);
        if (this.tick % 20 == 0) {
            this.plugin.getUpgradeEffects().tick(game);
            this.plugin.getCookieBlocks().tick(game);
            this.plugin.getCookieRain().tick(game);
        }
    }
}
