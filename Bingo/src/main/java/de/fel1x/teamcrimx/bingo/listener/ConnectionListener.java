package de.fel1x.teamcrimx.bingo.listener;

import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.game.BingoPlayer;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import de.fel1x.teamcrimx.bingo.timer.InGameTimer;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class ConnectionListener implements Listener {

    public static final int SLOT_TEAMS = 0;
    public static final int SLOT_VOTING = 1;
    public static final int SLOT_SETTINGS = 8;

    private static final ItemStack TEAMS = new ItemBuilder(Material.CHEST_MINECART)
            .setName(Messages.itemName("Wähle dein Team", NamedTextColor.GREEN)).toItemStack();
    private static final ItemStack VOTING = new ItemBuilder(Material.PAPER)
            .setName(Messages.itemName("Schwierigkeit", NamedTextColor.YELLOW)).toItemStack();
    private static final ItemStack SETTINGS = new ItemBuilder(Material.REPEATER)
            .setName(Messages.itemName("Einstellungen", NamedTextColor.RED)).toItemStack();

    private final Bingo bingo;

    public ConnectionListener(Bingo bingo) {
        this.bingo = bingo;
    }

    // nobody joins while the world is being generated
    @EventHandler
    public void on(AsyncPlayerPreLoginEvent event) {
        if (!this.bingo.getGamestate().isLobbyPhase() && !this.bingo.getGamestate().isRunning()
                && this.bingo.getGamestate() != de.fel1x.teamcrimx.bingo.game.Gamestate.ENDING) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                    Messages.error(Prefix.BINGO, "Die Welt wird noch generiert"));
        }
    }

    @EventHandler
    public void on(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        BingoPlayer bingoPlayer = this.bingo.getGame().join(player);
        event.joinMessage(null);

        UUID uniqueId = player.getUniqueId();
        String name = player.getName();
        Tasks.async(() -> this.bingo.getStatsService().load(uniqueId, name), bingoPlayer::setStats);

        this.bingo.resetPlayer(player);
        this.bingo.getScoreboardHandler().handleJoin(player);

        switch (this.bingo.getGamestate()) {
            case IDLE, LOBBY -> {
                this.bingo.getGame().getPlayers().add(player);
                player.setGameMode(GameMode.ADVENTURE);
                player.getInventory().setItem(SLOT_TEAMS, TEAMS);
                player.getInventory().setItem(SLOT_VOTING, VOTING);
                if (player.hasPermission("bingo.settings")) {
                    player.getInventory().setItem(SLOT_SETTINGS, SETTINGS);
                }
                Location spawn = this.bingo.getWaitingLobby().getSpawn();
                if (spawn != null) {
                    player.teleport(spawn);
                }
                event.joinMessage(Component.text().append(Component.text("» ", NamedTextColor.DARK_GRAY))
                        .append(player.displayName()).append(Component.text(" hat das Spiel betreten", NamedTextColor.GRAY)).build());
                this.bingo.getScoreboardHandler().updatePlayers();
                this.bingo.checkLobbyState();
            }
            case PREGAME, INGAME -> {
                this.bingo.makeSpectator(player);
                if (this.bingo.getTimer() instanceof InGameTimer inGameTimer) {
                    inGameTimer.addViewer(player);
                }
            }
            default -> {
                Location spawn = this.bingo.getWaitingLobby().getSpawn();
                if (spawn != null) {
                    player.teleport(spawn);
                }
            }
        }
    }

    @EventHandler
    public void on(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        BingoPlayer bingoPlayer = this.bingo.getPlayer(player);
        boolean playing = this.bingo.getGame().isPlaying(player);
        BingoTeam team = bingoPlayer != null ? bingoPlayer.getTeam() : null;

        event.quitMessage(playing ? Component.text().append(Component.text("« ", NamedTextColor.DARK_GRAY))
                .append(player.displayName()).append(Component.text(" hat das Spiel verlassen", NamedTextColor.GRAY)).build() : null);

        this.bingo.getInventories().removeVote(player);
        this.bingo.getScoreboardHandler().handleQuit(player);

        if (this.bingo.getGamestate().isLobbyPhase()) {
            // the team slot is free again
            this.bingo.getGame().quit(player);
            if (team != null) {
                this.bingo.getInventories().updateTeam(team);
            }
            this.bingo.getScoreboardHandler().updatePlayers();
            this.bingo.checkLobbyState();
            return;
        }

        // during a round the player stays in the team (the team keeps what it found)
        this.bingo.getGame().getPlayers().remove(player);
        this.bingo.getGame().getSpectators().remove(player);
        this.bingo.checkRemainingTeams();

        Bukkit.getScheduler().runTask(this.bingo, () -> {
            if (Bukkit.getOnlinePlayers().isEmpty() && !this.bingo.getGamestate().isLobbyPhase()) {
                Bukkit.getServer().shutdown();
            }
        });
    }
}
