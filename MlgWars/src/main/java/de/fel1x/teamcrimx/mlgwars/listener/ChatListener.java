package de.fel1x.teamcrimx.mlgwars.listener;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.UUID;

/**
 * Chat format, the separate spectator chat and the "gg" reward after a round.
 */
public class ChatListener implements Listener {

    private static final int GG_COINS = 10;
    private static final Component SPECTATOR_TAG = Component.text()
            .append(Component.text("[", NamedTextColor.DARK_GRAY))
            .append(Component.text("✖", NamedTextColor.DARK_RED))
            .append(Component.text("] ", NamedTextColor.DARK_GRAY)).build();

    private final MlgWars mlgWars;

    public ChatListener(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    // the event is asynchronous: only data which is safe to read from other threads is used here
    @EventHandler
    public void on(AsyncChatEvent event) {
        Player player = event.getPlayer();
        GamePlayer gamePlayer = this.mlgWars.getData().getGamePlayers().get(player.getUniqueId());
        if (gamePlayer == null) {
            return;
        }

        Gamestate gamestate = this.mlgWars.getGamestateHandler().getGamestate();
        boolean spectatorChat = this.mlgWars.getGamestateHandler().isRunning() && !gamePlayer.isPlayer();
        if (spectatorChat) {
            // living players must not get hints from the dead
            event.viewers().removeIf(viewer -> viewer instanceof Player other
                    && this.mlgWars.getData().getPlayers().contains(other));
        }

        Component name = gamePlayer.getChatName();
        event.renderer((source, sourceDisplayName, message, viewer) -> Component.text()
                .append(spectatorChat ? SPECTATOR_TAG : Component.empty())
                .append(name)
                .append(Component.text(" » ", NamedTextColor.DARK_GRAY))
                .append(message.colorIfAbsent(NamedTextColor.WHITE)).build());

        if (gamestate == Gamestate.ENDING && !gamePlayer.hasWrittenGG()) {
            String text = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
            if (text.equalsIgnoreCase("gg") || text.equalsIgnoreCase("bg")) {
                gamePlayer.setHasWrittenGG(true);
                this.rewardFairness(player, text.equalsIgnoreCase("gg"));
            }
        }
    }

    private void rewardFairness(Player player, boolean goodGame) {
        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> {
            if (goodGame) {
                CrimxAPI.get().coins().add(uniqueId, GG_COINS);
            } else {
                CrimxAPI.get().coins().removeUpTo(uniqueId, GG_COINS);
            }
        });
        player.sendMessage(Messages.info(Prefix.MLGWARS, "Du hast ",
                Messages.hl((goodGame ? "+" : "-") + GG_COINS + " Coins"), " erhalten"));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.75f);
    }
}
