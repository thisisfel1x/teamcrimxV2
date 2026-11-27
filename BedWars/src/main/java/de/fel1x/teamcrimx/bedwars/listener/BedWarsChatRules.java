package de.fel1x.teamcrimx.bedwars.listener;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatRules;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/**
 * Team chat in team modes during the round, spectators separately.
 */
public final class BedWarsChatRules implements GameChatRules {

    private final BedWars bedWars;

    public BedWarsChatRules(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    @Override
    public Component prefix() {
        return BedWars.PREFIX;
    }

    @Override
    public boolean isRunning() {
        return this.bedWars.getGamestate() == Gamestate.INGAME;
    }

    @Override
    public boolean isEnding() {
        return this.bedWars.getGamestate() == Gamestate.ENDING;
    }

    @Override
    public boolean isKnown(Player player) {
        return this.bedWars.getGame().get(player) != null;
    }

    @Override
    public boolean isPlaying(Player player) {
        return this.bedWars.getGame().isAlive(player);
    }

    @Override
    public @Nullable Collection<Player> teamChat(Player player) {
        if (this.bedWars.getMode().getTeamSize() <= 1) {
            return null;
        }
        BedWarsPlayer bedWarsPlayer = this.bedWars.getGame().get(player);
        BedWarsTeam team = bedWarsPlayer != null ? bedWarsPlayer.getTeam() : null;
        return team != null ? team.getMembers() : null;
    }

    @Override
    public boolean markGoodGame(Player player) {
        BedWarsPlayer bedWarsPlayer = this.bedWars.getGame().get(player);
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
