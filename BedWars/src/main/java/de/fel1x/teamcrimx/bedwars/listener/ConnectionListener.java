package de.fel1x.teamcrimx.bedwars.listener;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.bedwars.inventory.ForcemapInventory;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.GamePlayers;
import de.fel1x.teamcrimx.crimxpaper.game.vote.MapVote;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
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
    public static final int SLOT_FORCEMAP = 1;
    public static final int SLOT_MAP_VOTE = 2;
    public static final int SLOT_LEAVE = 8;

    public static final ItemStack TEAMS = new ItemBuilder(Material.WHITE_BED)
            .setName(Messages.itemName("Wähle dein Team", NamedTextColor.GREEN)).toItemStack();
    public static final ItemStack FORCEMAP = new ItemBuilder(Material.REDSTONE_TORCH)
            .setName(Messages.itemName("Forcemap", NamedTextColor.RED)).toItemStack();
    public static final ItemStack LEAVE = new ItemBuilder(Material.MAGMA_CREAM)
            .setName(Messages.itemName("Zurück zur Lobby", NamedTextColor.RED)).toItemStack();

    private final BedWars bedWars;

    public ConnectionListener(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    @EventHandler
    public void on(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        BedWarsGame game = this.bedWars.getGame();
        event.joinMessage(null);

        // spectators get an entry too (without team), so chat and /stats work for them
        BedWarsPlayer bedWarsPlayer = game.join(player);
        UUID uniqueId = player.getUniqueId();
        String name = player.getName();
        Tasks.async(() -> this.bedWars.getStatsService().load(uniqueId, name), bedWarsPlayer::setStats);

        this.bedWars.resetPlayer(player);
        this.bedWars.getScoreboardHandler().handleJoin(player);

        if (this.bedWars.getGamestate().isLobbyPhase()) {
            game.getLobbyPlayers().add(player);
            player.setGameMode(GameMode.ADVENTURE);
            player.getInventory().setItem(SLOT_TEAMS, TEAMS);
            player.getInventory().setItem(SLOT_LEAVE, LEAVE);
            if (player.hasPermission(ForcemapInventory.PERMISSION)) {
                player.getInventory().setItem(SLOT_FORCEMAP, FORCEMAP);
            }
            MapVote<?> mapVote = this.bedWars.getMapVote();
            if (mapVote != null && mapVote.isOpen() && player.hasPermission(BedWars.MAP_VOTE_PERMISSION)) {
                player.getInventory().setItem(SLOT_MAP_VOTE, MapVote.HOTBAR_ITEM);
            }
            Location spawn = this.bedWars.getWaitingLobby().getSpawn();
            if (spawn != null) {
                player.teleport(spawn);
            }
            event.joinMessage(GamePlayers.joinMessage(player));
            this.bedWars.getScoreboardHandler().updatePlayers();
            this.bedWars.checkLobbyState();
            this.bedWars.getPartyTeams().handleJoin(player);
            return;
        }

        // during the round and afterwards everybody new watches
        this.bedWars.makeSpectator(player);
    }

    @EventHandler
    public void on(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        BedWarsGame game = this.bedWars.getGame();
        BedWarsPlayer bedWarsPlayer = game.get(player);
        BedWarsTeam team = bedWarsPlayer != null ? bedWarsPlayer.getTeam() : null;
        boolean alive = game.isAlive(player);

        event.quitMessage(this.bedWars.getGamestate().isLobbyPhase() || alive ? GamePlayers.quitMessage(player) : null);
        this.bedWars.getScoreboardHandler().handleQuit(player);
        this.bedWars.getShopGui().remove(player);
        if (this.bedWars.getMapVote() != null) {
            this.bedWars.getMapVote().remove(player.getUniqueId());
        }

        if (this.bedWars.getGamestate().isLobbyPhase()) {
            // the team slot is free again
            game.remove(player);
            if (team != null) {
                this.bedWars.getTeamSelector().update(team);
            }
            this.bedWars.getScoreboardHandler().updatePlayers();
            this.bedWars.checkLobbyState();
            return;
        }

        if (bedWarsPlayer != null && team == null) {
            game.remove(player);
        }
        if (this.bedWars.getGamestate() == Gamestate.INGAME && alive && bedWarsPlayer != null && team != null) {
            // leaving during a fight counts as a kill of the last attacker
            UUID damager = bedWarsPlayer.getRecentDamager(BedWars.COMBAT_TAG_MILLIS);
            Player killer = damager != null ? Bukkit.getPlayer(damager) : null;
            if (killer != null) {
                this.bedWars.handleDeath(player, killer);
            }
            bedWarsPlayer.setAlive(false);
            this.bedWars.eliminateIfEmpty(team);
            this.bedWars.getScoreboardHandler().updateTeams();
        }

        Bukkit.getScheduler().runTask(this.bedWars, () -> {
            if (Bukkit.getOnlinePlayers().isEmpty() && !this.bedWars.getGamestate().isLobbyPhase()) {
                Bukkit.getServer().shutdown();
            }
        });
    }
}
