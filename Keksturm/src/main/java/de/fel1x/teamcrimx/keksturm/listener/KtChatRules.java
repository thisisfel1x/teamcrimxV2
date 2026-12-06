package de.fel1x.teamcrimx.keksturm.listener;

import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatRules;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.KtMatch;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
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

    // every rule asks the match of the player; the match manager limits the receivers to that match
    private @Nullable KtGame game(Player player) {
        KtMatch match = this.plugin.getMatch(player);
        return match != null ? match.getGameOrNull() : null;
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
        KtMatch match = this.plugin.getMatch(player);
        return match != null && match.getGamestate() == Gamestate.INGAME;
    }

    @Override
    public boolean isEnding(Player player) {
        KtMatch match = this.plugin.getMatch(player);
        return match != null && match.getGamestate() == Gamestate.ENDING;
    }

    @Override
    public boolean isKnown(Player player) {
        KtGame game = this.game(player);
        return game != null && game.get(player) != null;
    }

    @Override
    public boolean isPlaying(Player player) {
        KtGame game = this.game(player);
        return game != null && game.isPlaying(player);
    }

    @Override
    public @Nullable Collection<Player> teamChat(Player player) {
        KtMatch match = this.plugin.getMatch(player);
        KtGame game = match != null ? match.getGameOrNull() : null;
        if (game == null || match.getVariant().getTeamSize() <= 1) {
            return null;
        }
        KtTeam team = game.getTeam(player);
        return team != null ? team.getMembers() : null;
    }

    @Override
    public boolean markGoodGame(Player player) {
        KtGame game = this.game(player);
        KtPlayer ktPlayer = game != null ? game.get(player) : null;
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
