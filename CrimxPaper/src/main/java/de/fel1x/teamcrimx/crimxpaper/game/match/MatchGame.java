package de.fel1x.teamcrimx.crimxpaper.game.match;

/**
 * What the {@link MatchManager} needs from a game plugin.
 *
 * @param <M> the match class of the game
 */
public interface MatchGame<M extends GameMatch> {

    /** Creates a match; loading starts afterwards with {@link GameMatch#load()} */
    M createMatch(MatchContext context);

    /** @return the match created for players who arrive without an assignment (direct connect, tests) */
    MatchSpec defaultSpec();

    /** @return the waiting lobbies of the matches, {@code null} if the game has none */
    default @org.jetbrains.annotations.Nullable MatchLobbies lobbies() {
        return null;
    }
}
