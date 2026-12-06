package de.fel1x.teamcrimx.bingo.listener;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.game.BingoPlayer;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatRules;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/**
 * Team chat during the round, spectators separately - always within the match of the player.
 */
public final class BingoChatRules implements GameChatRules {

    private final Bingo bingo;

    public BingoChatRules(Bingo bingo) {
        this.bingo = bingo;
    }

    // every rule asks the match of the player; the match manager limits the receivers to that match
    private @Nullable BingoPlayer bingoPlayer(Player player) {
        BingoMatch match = this.bingo.getMatch(player);
        return match != null ? match.getPlayer(player) : null;
    }

    @Override
    public Component prefix() {
        return Prefix.BINGO;
    }

    @Override
    public boolean isRunning() {
        return false;
    }

    @Override
    public boolean isRunning(Player player) {
        BingoMatch match = this.bingo.getMatch(player);
        return match != null && match.getGamestate().isRunning();
    }

    @Override
    public boolean isEnding() {
        return false;
    }

    @Override
    public boolean isEnding(Player player) {
        BingoMatch match = this.bingo.getMatch(player);
        return match != null && match.getGamestate() == Gamestate.ENDING;
    }

    @Override
    public boolean isKnown(Player player) {
        return this.bingoPlayer(player) != null;
    }

    @Override
    public boolean isPlaying(Player player) {
        BingoMatch match = this.bingo.getMatch(player);
        return match != null && match.getGame().isPlaying(player);
    }

    @Override
    public @Nullable Collection<Player> teamChat(Player player) {
        BingoMatch match = this.bingo.getMatch(player);
        BingoPlayer bingoPlayer = match != null ? match.getPlayer(player) : null;
        BingoTeam team = bingoPlayer != null ? bingoPlayer.getTeam() : null;
        return team != null ? team.getMembers().stream().filter(match::contains).toList() : null;
    }

    @Override
    public boolean markGoodGame(Player player) {
        BingoPlayer bingoPlayer = this.bingoPlayer(player);
        if (bingoPlayer == null || bingoPlayer.hasWrittenGG()) {
            return false;
        }
        bingoPlayer.setWrittenGG(true);
        return true;
    }

    @Override
    public int goodGameCoins() {
        return this.bingo.getConfig().getInt("coins.gg", 10);
    }
}
