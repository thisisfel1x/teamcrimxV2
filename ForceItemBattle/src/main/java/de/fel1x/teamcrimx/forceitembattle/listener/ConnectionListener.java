package de.fel1x.teamcrimx.forceitembattle.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.GamePlayers;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.FibPlayer;
import de.fel1x.teamcrimx.forceitembattle.team.FibTeam;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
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
    private static final ItemStack VOTING = new ItemBuilder(Material.CLOCK)
            .setName(Messages.itemName("Spielzeit", NamedTextColor.YELLOW)).toItemStack();
    private static final ItemStack SETTINGS = new ItemBuilder(Material.REPEATER)
            .setName(Messages.itemName("Einstellungen", NamedTextColor.RED)).toItemStack();

    private final ForceItemBattle plugin;

    public ConnectionListener(ForceItemBattle plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void on(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        event.joinMessage(null);
        this.plugin.getResourcePack().sendTo(player);

        FibPlayer known = this.plugin.getGame().get(player);
        switch (this.plugin.getGamestate()) {
            case IDLE, LOBBY -> this.joinLobby(event, player);
            case PREGAME, INGAME -> {
                if (known != null && !known.isSpectator() && known.getTeam() != null) {
                    event.joinMessage(GamePlayers.joinMessage(player));
                    this.plugin.getScoreboardHandler().handleJoin(player);
                    this.plugin.rejoin(player, known);
                } else {
                    this.loadStats(player, this.plugin.getGame().join(player));
                    this.plugin.makeSpectator(player);
                    this.plugin.getScoreboardHandler().handleJoin(player);
                }
            }
            case RESULTS, ENDING -> {
                FibPlayer fibPlayer = this.plugin.getGame().join(player);
                if (known == null) {
                    fibPlayer.setSpectator(true);
                    this.loadStats(player, fibPlayer);
                }
                GamePlayers.reset(player);
                player.setGameMode(GameMode.ADVENTURE);
                Location spawn = this.plugin.getWaitingLobby().getSpawn();
                if (spawn != null) {
                    player.teleport(spawn);
                }
                this.plugin.getScoreboardHandler().handleJoin(player);
            }
        }
    }

    private void joinLobby(PlayerJoinEvent event, Player player) {
        FibPlayer fibPlayer = this.plugin.getGame().join(player);
        fibPlayer.setSpectator(false);
        this.loadStats(player, fibPlayer);

        GamePlayers.reset(player);
        player.setGameMode(GameMode.ADVENTURE);
        player.getInventory().setItem(SLOT_TEAMS, TEAMS);
        player.getInventory().setItem(SLOT_VOTING, VOTING);
        if (player.hasPermission("forceitembattle.settings")) {
            player.getInventory().setItem(SLOT_SETTINGS, SETTINGS);
        }
        Location spawn = this.plugin.getWaitingLobby().getSpawn();
        if (spawn != null) {
            player.teleport(spawn);
        }

        event.joinMessage(GamePlayers.joinMessage(player));
        this.plugin.getScoreboardHandler().handleJoin(player);
        this.plugin.getScoreboardHandler().updatePlayers();
        this.plugin.checkLobbyState();
        this.plugin.getPartyTeams().handleJoin(player);
    }

    private void loadStats(Player player, FibPlayer fibPlayer) {
        if (fibPlayer.isLoaded()) {
            return;
        }
        UUID uniqueId = player.getUniqueId();
        String name = player.getName();
        Tasks.async(() -> this.plugin.getStatsService().load(uniqueId, name), fibPlayer::setStats);
    }

    @EventHandler
    public void on(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        FibPlayer fibPlayer = this.plugin.getGame().get(player);
        boolean playing = fibPlayer != null && !fibPlayer.isSpectator();
        FibTeam team = fibPlayer != null ? fibPlayer.getTeam() : null;

        event.quitMessage(playing ? GamePlayers.quitMessage(player) : null);
        this.plugin.getInventories().removeVote(player);
        this.plugin.getScoreboardHandler().handleQuit(player);

        if (this.plugin.getGamestate().isLobbyPhase()) {
            // the team slot is free again
            this.plugin.getGame().remove(player.getUniqueId());
            this.plugin.getInventories().updateTeam(team);
            this.plugin.getScoreboardHandler().updatePlayers();
            this.plugin.checkLobbyState();
            return;
        }

        if (!playing) {
            this.plugin.getGame().remove(player.getUniqueId());
        } else {
            // the player stays in the team and can rejoin; the item above the head must not stay behind
            fibPlayer.removeItem();
        }

        Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (Bukkit.getOnlinePlayers().isEmpty() && !this.plugin.getGamestate().isLobbyPhase()) {
                Bukkit.getServer().shutdown();
            }
        });
    }
}
