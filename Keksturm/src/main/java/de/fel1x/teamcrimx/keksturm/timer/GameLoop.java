package de.fel1x.teamcrimx.keksturm.timer;

import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

/**
 * Runs every tick during the round: the apprentices and the machines every tick, upgrades, cookie
 * blocks and the cookie rain once per second.
 */
public final class GameLoop {

    private final KtMatch match;
    private @Nullable BukkitTask task;
    private long tick;

    public GameLoop(KtMatch match) {
        this.match = match;
    }

    public void start() {
        this.task = this.match.tasks().timer(this::run, 1L, 1L);
    }

    public void cancel() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
    }

    private void run() {
        if (this.match.getGamestate() != Gamestate.INGAME) {
            return;
        }
        KtGame game = this.match.getGame();
        this.tick++;
        this.match.getTowerBuilder().tick(game);
        // the tower builder may have ended the round
        if (this.match.getGamestate() != Gamestate.INGAME) {
            return;
        }
        this.match.getMachineManager().tick(game, this.tick);
        if (this.tick % 20 == 0) {
            this.match.getUpgradeEffects().tick(game);
            this.match.getCookieBlocks().tick(game);
            this.match.getCookieRain().tick(game);
        }
    }
}
