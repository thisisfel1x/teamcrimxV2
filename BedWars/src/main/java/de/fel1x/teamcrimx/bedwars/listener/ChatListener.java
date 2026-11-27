package de.fel1x.teamcrimx.bedwars.listener;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * During a round players write in their team chat (in team modes); {@code @a <text>} writes to everybody.
 * Spectators only talk to spectators.
 */
public class ChatListener implements Listener {

    private static final Pattern ALL_PREFIX = Pattern.compile("^@a(ll)? ");
    private static final Component SPECTATOR_TAG = Component.text()
            .append(Component.text("[", NamedTextColor.DARK_GRAY)).append(Component.text("✖", NamedTextColor.DARK_RED))
            .append(Component.text("] ", NamedTextColor.DARK_GRAY)).build();
    private static final Component TEAM_TAG = Component.text("[Team] ", NamedTextColor.DARK_GRAY);
    private static final Component ALL_TAG = Component.text("[@all] ", NamedTextColor.GRAY);

    private final BedWars bedWars;

    public ChatListener(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    @EventHandler
    public void on(AsyncChatEvent event) {
        Player player = event.getPlayer();
        BedWarsPlayer bedWarsPlayer = this.bedWars.getGame().get(player);
        Gamestate gamestate = this.bedWars.getGamestate();
        if (bedWarsPlayer == null) {
            return;
        }

        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
        Component tag = Component.empty();

        if (gamestate == Gamestate.INGAME) {
            BedWarsTeam team = bedWarsPlayer.getTeam();
            if (!this.bedWars.getGame().isAlive(player)) {
                tag = SPECTATOR_TAG;
                event.viewers().removeIf(viewer -> viewer instanceof Player other && this.bedWars.getGame().isAlive(other));
            } else if (ALL_PREFIX.matcher(plain).find()) {
                tag = ALL_TAG;
                event.message(event.message().replaceText(TextReplacementConfig.builder().match(ALL_PREFIX).replacement("").once().build()));
            } else if (team != null && this.bedWars.getMode().getTeamSize() > 1) {
                tag = TEAM_TAG;
                event.viewers().removeIf(viewer -> viewer instanceof Player other && !team.getMembers().contains(other));
            }
        }

        Component prefix = tag;
        event.renderer((source, displayName, message, viewer) -> Component.text()
                .append(prefix).append(displayName)
                .append(Component.text(" » ", NamedTextColor.DARK_GRAY))
                .append(message.colorIfAbsent(NamedTextColor.WHITE)).build());

        if (gamestate == Gamestate.ENDING && !bedWarsPlayer.hasWrittenGG()
                && (plain.trim().equalsIgnoreCase("gg") || plain.trim().equalsIgnoreCase("bg"))) {
            bedWarsPlayer.setWrittenGG(true);
            boolean goodGame = plain.trim().equalsIgnoreCase("gg");
            int coins = this.bedWars.getConfig().getInt("coins.gg", 10);
            UUID uniqueId = player.getUniqueId();
            CrimxAPI.get().async(() -> {
                if (goodGame) {
                    CrimxAPI.get().coins().add(uniqueId, coins);
                } else {
                    CrimxAPI.get().coins().removeUpTo(uniqueId, coins);
                }
            });
            player.sendMessage(Messages.info(BedWars.PREFIX, "Du hast ", Messages.hl((goodGame ? "+" : "-") + coins + " Coins"), " erhalten"));
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.75f);
        }
    }
}
