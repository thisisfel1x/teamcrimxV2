package de.fel1x.teamcrimx.crimxlobby.connectfour;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Invitations and running rounds of connect four ("Duell" item of the lobby).
 */
public final class ConnectFourManager {

    public static final Component PREFIX = Prefix.of("VierGewinnt", TextColor.color(0x00DE16));
    private static final long INVITE_LIFETIME_MILLIS = 30_000L;

    private final List<ConnectFourGame> games = new ArrayList<>();
    /** inviter -> invitation; one open invitation per player */
    private final Map<UUID, Invitation> invitations = new HashMap<>();

    public @Nullable ConnectFourGame getGame(Player player) {
        for (ConnectFourGame game : this.games) {
            if (game.isPlaying(player)) {
                return game;
            }
        }
        return null;
    }

    public void invite(Player inviter, Player target) {
        if (this.getGame(inviter) != null) {
            return;
        }
        if (this.getGame(target) != null) {
            inviter.sendMessage(Messages.info(PREFIX, target.displayName(), " befindet sich bereits in einer Runde"));
            return;
        }

        Invitation existing = this.invitations.get(inviter.getUniqueId());
        if (existing != null && !existing.isExpired()) {
            inviter.sendMessage(Messages.info(PREFIX, "Du hast erst kürzlich einen ",
                    Messages.text("anderen Spieler", NamedTextColor.RED), " eingeladen"));
            return;
        }

        // inviting somebody who invited you starts the round right away
        Invitation reverse = this.invitations.get(target.getUniqueId());
        if (reverse != null && !reverse.isExpired() && reverse.target().equals(inviter.getUniqueId())) {
            this.accept(inviter, target.getUniqueId());
            return;
        }

        this.invitations.put(inviter.getUniqueId(), new Invitation(target.getUniqueId(), System.currentTimeMillis()));
        inviter.sendMessage(Messages.info(PREFIX, "Du hast ", target.displayName(), " eingeladen"));
        target.sendMessage(Messages.info(PREFIX, "Du wurdest von ", inviter.displayName(), " eingeladen. Klicke zum ",
                Component.text("ANNEHMEN", NamedTextColor.GREEN, TextDecoration.BOLD)
                        .clickEvent(ClickEvent.runCommand("/connectfour accept " + inviter.getUniqueId()))));
    }

    public void accept(Player player, UUID inviterId) {
        Invitation invitation = this.invitations.get(inviterId);
        Player inviter = Bukkit.getPlayer(inviterId);

        if (inviter == null) {
            player.sendMessage(Messages.info(PREFIX, "Der Spieler ist nicht mehr online"));
            return;
        }
        if (invitation == null || invitation.isExpired() || !invitation.target().equals(player.getUniqueId())) {
            player.sendMessage(Messages.info(PREFIX, "Die Einladung ist abgelaufen"));
            return;
        }
        if (this.getGame(inviter) != null || this.getGame(player) != null) {
            player.sendMessage(Messages.info(PREFIX, inviter.displayName(), " spielt bereits eine Runde"));
            return;
        }

        this.invitations.remove(inviterId);
        this.invitations.remove(player.getUniqueId());

        ConnectFourGame game = new ConnectFourGame(this, player, inviter);
        this.games.add(game);
        game.start();
    }

    /**
     * The opponent wins if a player leaves during a round.
     */
    public void handleQuit(Player player) {
        this.invitations.remove(player.getUniqueId());
        ConnectFourGame game = this.getGame(player);
        if (game != null) {
            game.finish(game.getOpponent(player), false);
        }
    }

    void remove(ConnectFourGame game) {
        this.games.remove(game);
    }

    private record Invitation(UUID target, long createdAt) {

        boolean isExpired() {
            return System.currentTimeMillis() - this.createdAt > INVITE_LIFETIME_MILLIS;
        }
    }
}
