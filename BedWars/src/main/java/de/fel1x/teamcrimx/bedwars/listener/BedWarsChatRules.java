package de.fel1x.teamcrimx.bedwars.listener;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.BedWarsMatch;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatRules;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/**
 * Team chat in team modes during the round, spectators separately. Every rule asks the match of
 * the player; the match manager already limits the receivers to that match.
 */
public final class BedWarsChatRules implements GameChatRules {

    private final BedWars bedWars;

    public BedWarsChatRules(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    private @Nullable BedWarsGame game(Player player) {
        BedWarsMatch match = this.bedWars.getMatch(player);
        return match != null ? match.getGameOrNull() : null;
    }

    @Override
    public Component prefix() {
        return BedWars.PREFIX;
    }

    @Override
    public boolean isRunning() {
        return false;
    }

    @Override
    public boolean isEnding() {
        return false;
    }

    @Override
    public boolean isRunning(Player player) {
        BedWarsMatch match = this.bedWars.getMatch(player);
        return match != null && match.getGamestate() == Gamestate.INGAME;
    }

    @Override
    public boolean isEnding(Player player) {
        BedWarsMatch match = this.bedWars.getMatch(player);
        return match != null && match.getGamestate() == Gamestate.ENDING;
    }

    @Override
    public boolean isKnown(Player player) {
        BedWarsGame game = this.game(player);
        return game != null && game.get(player) != null;
    }

    @Override
    public boolean isPlaying(Player player) {
        BedWarsGame game = this.game(player);
        return game != null && game.isAlive(player);
    }

    @Override
    public @Nullable Collection<Player> teamChat(Player player) {
        BedWarsMatch match = this.bedWars.getMatch(player);
        BedWarsGame game = match != null ? match.getGameOrNull() : null;
        if (game == null || match.getMode().getTeamSize() <= 1) {
            return null;
        }
        BedWarsPlayer bedWarsPlayer = game.get(player);
        BedWarsTeam team = bedWarsPlayer != null ? bedWarsPlayer.getTeam() : null;
        return team != null ? team.getMembers() : null;
    }

    @Override
    public boolean markGoodGame(Player player) {
        BedWarsGame game = this.game(player);
        BedWarsPlayer bedWarsPlayer = game != null ? game.get(player) : null;
        if (bedWarsPlayer == null || bedWarsPlayer.hasWrittenGG()) {
            return false;
        }
        bedWarsPlayer.setWrittenGG(true);
        return true;
    }

    @Override
    public int goodGameCoins() {
        return this.bedWars.getConfig().getInt("coins.gg", 10);
    }
}
