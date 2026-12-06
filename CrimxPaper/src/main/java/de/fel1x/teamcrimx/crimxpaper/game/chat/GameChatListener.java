package de.fel1x.teamcrimx.crimxpaper.game.chat;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.nick.NickManager;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Chat of a game server:
 * <ul>
 *     <li>during a round spectators only talk to spectators</li>
 *     <li>in team modes players write to their team, {@code @a <text>} writes to everybody</li>
 *     <li>after the round "gg" gives coins, "bg" takes them (once per player)</li>
 * </ul>
 */
public class GameChatListener implements Listener {

    private static final Pattern ALL_PREFIX = Pattern.compile("^@a(ll)? ");
    private static final Component SPECTATOR_TAG = Component.text()
            .append(Component.text("[", NamedTextColor.DARK_GRAY)).append(Component.text("✖", NamedTextColor.DARK_RED))
            .append(Component.text("] ", NamedTextColor.DARK_GRAY)).build();
    private static final Component TEAM_TAG = Component.text("[Team] ", NamedTextColor.DARK_GRAY);
    private static final Component ALL_TAG = Component.text("[@all] ", NamedTextColor.GRAY);

    private final GameChatRules rules;

    public GameChatListener(GameChatRules rules) {
        this.rules = rules;
    }

    @EventHandler
    public void on(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (!this.rules.isKnown(player)) {
            return;
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
        Component tag = Component.empty();

        if (this.rules.isRunning(player)) {
            Collection<Player> team = this.rules.teamChat(player);
            if (!this.rules.isPlaying(player)) {
                // living players must not get hints from the dead
                tag = SPECTATOR_TAG;
                event.viewers().removeIf(viewer -> viewer instanceof Player other && this.rules.isPlaying(other));
            } else if (team != null && ALL_PREFIX.matcher(plain).find()) {
                tag = ALL_TAG;
                event.message(event.message().replaceText(TextReplacementConfig.builder().match(ALL_PREFIX).replacement("").once().build()));
            } else if (team != null) {
                tag = TEAM_TAG;
                event.viewers().removeIf(viewer -> viewer instanceof Player other && !team.contains(other));
            }
        }

        Component prefix = tag;
        Component name = this.rules.chatName(player);
        NickManager nicks = CrimxPaper.getInstance().getNickManager();
        // party members, team members with the permission and the console see who is behind a nick
        Component revealed = nicks.isNicked(player) ? nicks.reveal(player, name) : name;
        event.renderer((source, displayName, message, viewer) -> Component.text()
                .append(prefix).append(!(viewer instanceof Player other) || nicks.canSeeReal(other, source) ? revealed : name)
                .append(Component.text(" » ", NamedTextColor.DARK_GRAY))
                .append(message.colorIfAbsent(NamedTextColor.WHITE)).build());

        String trimmed = plain.trim();
        if (this.rules.isEnding(player) && (trimmed.equalsIgnoreCase("gg") || trimmed.equalsIgnoreCase("bg"))
                && this.rules.markGoodGame(player)) {
            this.reward(player, trimmed.equalsIgnoreCase("gg"));
        }
    }

    private void reward(Player player, boolean goodGame) {
        int coins = this.rules.goodGameCoins();
        UUID uniqueId = player.getUniqueId();
        CrimxAPI.get().async(() -> {
            if (goodGame) {
                CrimxAPI.get().coins().add(uniqueId, coins);
            } else {
                CrimxAPI.get().coins().removeUpTo(uniqueId, coins);
            }
        });
        player.sendMessage(Messages.info(this.rules.prefix(), "Du hast ", Messages.hl((goodGame ? "+" : "-") + coins + " Coins"), " erhalten"));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.75f);
    }
}
