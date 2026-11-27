package de.fel1x.teamcrimx.crimxpaper.game.timer;

import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Holds the active {@link GameTimer} of a game. Starting a timer stops the previous one.
 *
 * @param <S> the game state enum of the game
 */
public final class GameTimers<S> {

    private final S initialState;
    private final Consumer<S> beforeStart;
    private final Runnable afterStart;
    private @Nullable GameTimer<?, S> current;

    /**
     * @param initialState state while no timer was started yet
     * @param beforeStart  called with the new state before the timer starts
     * @param afterStart   called after the timer started (e.g. to publish the server state)
     */
    public GameTimers(S initialState, Consumer<S> beforeStart, Runnable afterStart) {
        this.initialState = initialState;
        this.beforeStart = beforeStart;
        this.afterStart = afterStart;
    }

    public GameTimers(S initialState, Runnable afterStart) {
        this(initialState, state -> {
        }, afterStart);
    }

    public void start(GameTimer<?, S> next) {
        if (this.current != null) {
            this.current.stop();
        }
        this.current = next;
        this.beforeStart.accept(next.getGamestate());
        next.start(this);
        this.afterStart.run();
    }

    /** Stops the active timer (plugin shutdown) */
    public void stop() {
        if (this.current != null) {
            this.current.stop();
            this.current = null;
        }
    }

    public @Nullable GameTimer<?, S> current() {
        return this.current;
    }

    public S state() {
        return this.current != null ? this.current.getGamestate() : this.initialState;
    }
}
