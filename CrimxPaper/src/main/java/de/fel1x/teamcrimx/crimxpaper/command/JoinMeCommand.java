package de.fel1x.teamcrimx.crimxpaper.command;

import com.destroystokyo.paper.profile.PlayerProfile;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxapi.user.NetworkUser;
import de.fel1x.teamcrimx.crimxapi.match.MatchInfo;
import de.fel1x.teamcrimx.crimxapi.match.MatchRole;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.game.match.GameMatch;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchManager;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * {@code /joinme} broadcasts an invitation to the current game server to the whole network,
 * {@code /joinme join <server>} (the click action of the broadcast) connects to it.
 */
public class JoinMeCommand implements TabExecutor {

    private static final long COOLDOWN_MILLIS = 2 * 60 * 1000L;
    private static final int HEAD_SIZE = 8;
    private static final Component LINE = Component.text(" " + "-".repeat(34), NamedTextColor.GRAY, TextDecoration.STRIKETHROUGH);

    private final CrimxPaper plugin;
    private final CrimxAPI api = CrimxAPI.get();

    public JoinMeCommand(CrimxPaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("join")) {
            this.join(player, args[1]);
            return true;
        }

        if (this.plugin.isLobbyTask(this.api.network().getCurrentTaskName())) {
            player.sendMessage(Messages.error(Prefix.JOIN_ME, "Du kannst auf der Lobby kein JoinMe erstellen"));
            return true;
        }

        // on a server with matches the invitation is for the match, which players see as server
        MatchManager<?> matches = MatchManager.current();
        GameMatch match = matches != null ? matches.byPlayer(player) : null;
        int online = match != null ? match.players().size() : Bukkit.getOnlinePlayers().size();
        int max = match != null ? match.maxPlayers() : Bukkit.getMaxPlayers();
        // game plugins put the current map into the motd
        String map = match != null ? (match.mapName() != null ? match.mapName() : "-")
                : PlainTextComponentSerializer.plainText().serialize(Bukkit.motd());
        String serverName = match != null ? match.id() : this.api.network().getCurrentServerName();

        UUID uniqueId = player.getUniqueId();
        URL skinUrl = skinUrl(player.getPlayerProfile());
        boolean bypass = player.hasPermission("crimxapi.joinme.bypass");

        Tasks.async(() -> {
            NetworkUser user = this.api.users().find(uniqueId);
            long now = System.currentTimeMillis();
            if (!bypass && user != null && user.lastJoinMe() + COOLDOWN_MILLIS > now) {
                long seconds = (user.lastJoinMe() + COOLDOWN_MILLIS - now) / 1000 + 1;
                player.sendMessage(Messages.error(Prefix.JOIN_ME, "Bitte warte noch " + seconds + " Sekunden"));
                return;
            }
            this.api.users().setLastJoinMe(uniqueId, now);

            Component join = Component.text("*hier*", NamedTextColor.YELLOW, TextDecoration.BOLD)
                    .clickEvent(ClickEvent.runCommand("/joinme join " + serverName))
                    .hoverEvent(HoverEvent.showText(Component.text("Klicke, um zu joinen", NamedTextColor.YELLOW)));

            Component[] text = new Component[HEAD_SIZE];
            text[0] = LINE;
            text[2] = Messages.join(NamedTextColor.GRAY, " ", this.api.network().getDisplayName(uniqueId),
                    " spielt nun auf ", Messages.text(serverName, NamedTextColor.GREEN));
            text[3] = Messages.join(NamedTextColor.GRAY, " Klicke ", join, ", um zu joinen");
            text[5] = Messages.join(NamedTextColor.GRAY, " Spieler online: ", Messages.text(online, NamedTextColor.GREEN),
                    Messages.text("/", NamedTextColor.DARK_GRAY), Messages.text(max, NamedTextColor.RED),
                    Prefix.SEPARATOR, "Map: ", Messages.hl(map));
            text[7] = LINE;

            List<Component> head = renderHead(skinUrl);
            TextComponent.Builder message = Component.text().append(Component.newline());
            for (int row = 0; row < HEAD_SIZE; row++) {
                message.append(head.get(row));
                if (text[row] != null) {
                    message.append(text[row]);
                }
                message.append(Component.newline());
            }
            this.api.network().broadcastMessage(message.build());
        });
        return true;
    }

    // the target is a match (shown as server) or a server without matches
    private void join(Player player, String target) {
        UUID uniqueId = player.getUniqueId();
        String current = this.api.network().getCurrentServerName();
        Tasks.async(() -> {
            MatchInfo match = this.api.matches().byId(target);
            if (match != null) {
                if (match.contains(uniqueId)) {
                    player.sendMessage(Messages.info(Prefix.JOIN_ME, "Du bist bereits auf diesem Server"));
                    return;
                }
                this.api.matchRouter().send(uniqueId, match, match.isJoinable() ? MatchRole.PLAY : MatchRole.SPECTATE);
                return;
            }
            if (target.equalsIgnoreCase(current)) {
                player.sendMessage(Messages.info(Prefix.JOIN_ME, "Du bist bereits auf diesem Server"));
                return;
            }
            this.api.network().connect(uniqueId, target);
        });
    }

    private static @Nullable URL skinUrl(PlayerProfile profile) {
        try {
            return profile.getTextures().getSkin();
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /**
     * Renders the face of a skin as 8 chat lines of colored squares (blocking - downloads the skin).
     */
    private static List<Component> renderHead(@Nullable URL skinUrl) {
        List<Component> rows = new ArrayList<>(HEAD_SIZE);
        BufferedImage skin = null;
        try {
            if (skinUrl != null) {
                skin = ImageIO.read(skinUrl);
            }
        } catch (Exception ignored) {
            // texture server not reachable - fall back to a gray head
        }

        for (int y = 0; y < HEAD_SIZE; y++) {
            TextComponent.Builder row = Component.text();
            for (int x = 0; x < HEAD_SIZE; x++) {
                int color = 0x555555;
                if (skin != null) {
                    int hat = skin.getRGB(40 + x, 8 + y);
                    // the hat layer covers the face wherever it is not transparent
                    color = (hat >>> 24) > 127 ? hat : skin.getRGB(8 + x, 8 + y);
                }
                row.append(Component.text("⬛", TextColor.color(color & 0xFFFFFF)));
            }
            rows.add(row.build());
        }
        return rows;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
