package de.fel1x.teamcrimx.bingo.listener;

import de.fel1x.teamcrimx.bingo.Bingo;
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
 * Team chat during the round, spectators separately.
 */
public final class BingoChatRules implements GameChatRules {

    private final Bingo bingo;

    public BingoChatRules(Bingo bingo) {
        this.bingo = bingo;
    }

    @Override
    public Component prefix() {
        return Prefix.BINGO;
    }

    @Override
    public boolean isRunning() {
        return this.bingo.getGamestate().isRunning();
    }

    @Override
    public boolean isEnding() {
        return this.bingo.getGamestate() == Gamestate.ENDING;
    }

    @Override
    public boolean isKnown(Player player) {
        return this.bingo.getPlayer(player) != null;
    }

    @Override
    public boolean isPlaying(Player player) {
        return this.bingo.getGame().isPlaying(player);
    }

    @Override
    public @Nullable Collection<Player> teamChat(Player player) {
        BingoPlayer bingoPlayer = this.bingo.getPlayer(player);
        BingoTeam team = bingoPlayer != null ? bingoPlayer.getTeam() : null;
        return team != null ? team.getMembers() : null;
    }

    @Override
    public boolean markGoodGame(Player player) {
        BingoPlayer bingoPlayer = this.bingo.getPlayer(player);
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
