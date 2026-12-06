package de.fel1x.teamcrimx.crimxpaper.game.chat;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/**
 * What {@link GameChatListener} needs to know about a game. Called from the asynchronous chat
 * thread - implementations only read data that is safe to read from other threads.
 */
public interface GameChatRules {

    /** prefix of messages about the gg reward */
    Component prefix();

    /** @return {@code true} while a round runs: spectators and (optionally) teams chat separately */
    boolean isRunning();

    /**
     * @return {@code true} while the round of the player runs; servers with several matches answer
     * per match, the default asks {@link #isRunning()}
     */
    default boolean isRunning(Player player) {
        return this.isRunning();
    }

    /** @return {@code true} after the round: "gg" is rewarded */
    boolean isEnding();

    /** @return {@code true} after the round of the player, the default asks {@link #isEnding()} */
    default boolean isEnding(Player player) {
        return this.isEnding();
    }

    /** @return {@code false} for players who do not take part in the chat at all (not loaded yet) */
    default boolean isKnown(Player player) {
        return true;
    }

    /** @return {@code true} if the player is still in the round (not a spectator) */
    boolean isPlaying(Player player);

    /**
     * @return the members of the team chat of the player, {@code null} if the game has no team chat
     * (solo modes) - then everybody writes to everybody
     */
    @Nullable Collection<Player> teamChat(Player player);

    /** @return the name shown in the chat */
    default Component chatName(Player player) {
        return player.displayName();
    }

    /**
     * Remembers that the player wrote "gg"/"bg" after the round.
     *
     * @return {@code true} the first time - only then the reward is given
     */
    boolean markGoodGame(Player player);

    /** @return coins for "gg" (and taken for "bg") */
    int goodGameCoins();
}
