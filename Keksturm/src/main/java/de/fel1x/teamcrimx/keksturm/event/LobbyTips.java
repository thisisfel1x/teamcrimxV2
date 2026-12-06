package de.fel1x.teamcrimx.keksturm.event;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import de.fel1x.teamcrimx.keksturm.stats.KtStats;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Tips in the waiting lobby; experienced players get tips for experienced players.
 */
public final class LobbyTips {

    private final KtConfig config;
    private int seconds;

    public LobbyTips(KtConfig config) {
        this.config = config;
    }

    /**
     * Called once per second in the waiting lobby.
     */
    public void tick(KtGame game) {
        if (++this.seconds % this.config.getTipsInterval() != 0) {
            return;
        }
        for (KtPlayer ktPlayer : game.getPlayers()) {
            Player player = ktPlayer.getPlayer();
            if (player == null || !ktPlayer.isLoaded()) {
                continue;
            }
            int wins = ktPlayer.getStats().get(KtStats.GAMES_WON);
            List<KtConfig.Tip> tips = this.config.getTips().stream().filter(tip -> wins >= tip.minWins()).toList();
            if (!tips.isEmpty()) {
                KtConfig.Tip tip = tips.get(ThreadLocalRandom.current().nextInt(tips.size()));
                player.sendMessage(Messages.info(Keksturm.PREFIX, Messages.hl("Tipp"), " ", tip.text()));
            }
        }
    }
}
