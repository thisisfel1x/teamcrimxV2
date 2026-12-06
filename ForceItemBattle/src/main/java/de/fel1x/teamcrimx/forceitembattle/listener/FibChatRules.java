package de.fel1x.teamcrimx.forceitembattle.listener;

import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatRules;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.FibPlayer;
import de.fel1x.teamcrimx.forceitembattle.team.FibTeam;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/**
 * Team chat during the round, spectators separately; gg is rewarded during the results and the ending.
 */
public final class FibChatRules implements GameChatRules {

    private final ForceItemBattle plugin;

    public FibChatRules(ForceItemBattle plugin) {
        this.plugin = plugin;
    }

    @Override
    public Component prefix() {
        return Prefix.FORCE_ITEM_BATTLE;
    }

    @Override
    public boolean isRunning() {
        return this.plugin.getGamestate().isRunning();
    }

    @Override
    public boolean isEnding() {
        return this.plugin.getGamestate().isOver();
    }

    @Override
    public boolean isKnown(Player player) {
        return this.plugin.getGame().get(player) != null;
    }

    @Override
    public boolean isPlaying(Player player) {
        return this.plugin.getGame().isPlaying(player);
    }

    @Override
    public @Nullable Collection<Player> teamChat(Player player) {
        if (this.plugin.getSize().teamSize() <= 1) {
            return null;
        }
        FibPlayer fibPlayer = this.plugin.getGame().get(player);
        FibTeam team = fibPlayer != null ? fibPlayer.getTeam() : null;
        return team != null ? team.getMembers() : null;
    }

    @Override
    public boolean markGoodGame(Player player) {
        FibPlayer fibPlayer = this.plugin.getGame().get(player);
        if (fibPlayer == null || fibPlayer.hasWrittenGG()) {
            return false;
        }
        fibPlayer.setWrittenGG(true);
        return true;
    }

    @Override
    public int goodGameCoins() {
        return this.plugin.getConfig().getInt("coins.gg", 10);
    }
}
