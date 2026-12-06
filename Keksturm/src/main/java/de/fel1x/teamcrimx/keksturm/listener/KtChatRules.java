package de.fel1x.teamcrimx.keksturm.listener;

import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatRules;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/**
 * Team chat during the round (all variants have teams except 6x1), spectators separately.
 */
public final class KtChatRules implements GameChatRules {

    private final Keksturm plugin;

    public KtChatRules(Keksturm plugin) {
        this.plugin = plugin;
    }

    @Override
    public Component prefix() {
        return Keksturm.PREFIX;
    }

    @Override
    public boolean isRunning() {
        return this.plugin.getGamestate() == Gamestate.INGAME;
    }

    @Override
    public boolean isEnding() {
        return this.plugin.getGamestate() == Gamestate.ENDING;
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
        if (this.plugin.getVariant().getTeamSize() <= 1) {
            return null;
        }
        KtTeam team = this.plugin.getGame().getTeam(player);
        return team != null ? team.getMembers() : null;
    }

    @Override
    public boolean markGoodGame(Player player) {
        KtPlayer ktPlayer = this.plugin.getGame().get(player);
        if (ktPlayer == null || ktPlayer.hasWrittenGG()) {
            return false;
        }
        ktPlayer.setWrittenGG(true);
        return true;
    }

    @Override
    public int goodGameCoins() {
        return this.plugin.getKtConfig().getGoodGameCoins();
    }
}
