package de.fel1x.teamcrimx.mlgwars.listener;

import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatRules;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/**
 * MlgWars has no team chat; spectators talk separately during the round.
 */
public final class MlgWarsChatRules implements GameChatRules {

    private static final int GG_COINS = 10;

    private final MlgWars mlgWars;

    public MlgWarsChatRules(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    private @Nullable GamePlayer gamePlayer(Player player) {
        return this.mlgWars.getData().getGamePlayers().get(player.getUniqueId());
    }

    @Override
    public Component prefix() {
        return Prefix.MLGWARS;
    }

    @Override
    public boolean isRunning() {
        return this.mlgWars.getGamestateHandler().isRunning();
    }

    @Override
    public boolean isEnding() {
        return this.mlgWars.getGamestateHandler().getGamestate() == Gamestate.ENDING;
    }

    @Override
    public boolean isKnown(Player player) {
        return this.gamePlayer(player) != null;
    }

    @Override
    public boolean isPlaying(Player player) {
        return this.mlgWars.getData().getPlayers().contains(player);
    }

    @Override
    public @Nullable Collection<Player> teamChat(Player player) {
        return null;
    }

    @Override
    public Component chatName(Player player) {
        GamePlayer gamePlayer = this.gamePlayer(player);
        return gamePlayer != null ? gamePlayer.getChatName() : player.displayName();
    }

    @Override
    public boolean markGoodGame(Player player) {
        GamePlayer gamePlayer = this.gamePlayer(player);
        if (gamePlayer == null || gamePlayer.hasWrittenGG()) {
            return false;
        }
        gamePlayer.setHasWrittenGG(true);
        return true;
    }

    @Override
    public int goodGameCoins() {
        return GG_COINS;
    }
}
