package de.fel1x.teamcrimx.crimxpaper.game.match;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import net.kyori.adventure.audience.Audience;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * A {@link GameTimer} of one match: it runs on the tasks of the match (stopped with the match) and
 * its sounds and messages only reach the match.
 *
 * @param <M> the match class of the game, available as {@link #match}
 * @param <S> the game state enum of the game
 */
public abstract class MatchTimer<M extends GameMatch, S> extends GameTimer<Plugin, S> {

    protected final M match;

    protected MatchTimer(M match, S gamestate) {
        this(match, gamestate, 20L);
    }

    protected MatchTimer(M match, S gamestate, long periodTicks) {
        super(match.plugin(), gamestate, periodTicks);
        this.match = match;
    }

    @Override
    protected BukkitTask schedule(Runnable tick, long periodTicks) {
        return this.match.tasks().timer(tick, 0L, periodTicks);
    }

    @Override
    protected Audience audience() {
        return this.match.audience();
    }
}
