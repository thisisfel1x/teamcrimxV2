package de.fel1x.teamcrimx.keksturm.listener;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.GamePlayers;
import de.fel1x.teamcrimx.crimxpaper.game.vote.MapVote;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.keksturm.Keksturm;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.inventory.ForcemapInventory;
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

/**
 * Joining and leaving. In the lobby a player gets the lobby items; during the round players of a
 * team continue after a rejoin, everybody else watches.
 */
public class ConnectionListener implements Listener {

    public static final int SLOT_TEAMS = 0;
    public static final int SLOT_FORCEMAP = 1;
    /** the particle switch is on the third slot */
    public static final int SLOT_PARTICLES = 2;
    public static final int SLOT_MAP_VOTE = 3;
    public static final int SLOT_LEAVE = 8;

    public static final ItemStack TEAMS = new ItemBuilder(Material.WHITE_BED)
            .setName(Messages.itemName("Wähle dein Team", NamedTextColor.GREEN)).toItemStack();
    public static final ItemStack FORCEMAP = new ItemBuilder(Material.REDSTONE_TORCH)
            .setName(Messages.itemName("Forcemap", NamedTextColor.RED)).toItemStack();
    public static final ItemStack PARTICLES = new ItemBuilder(Material.BLAZE_POWDER)
            .setName(Messages.itemName("Partikel ein/aus", NamedTextColor.YELLOW)).toItemStack();
    public static final ItemStack LEAVE = new ItemBuilder(Material.MAGMA_CREAM)
            .setName(Messages.itemName("Zurück zur Lobby", NamedTextColor.RED)).toItemStack();

    private final Keksturm plugin;

    public ConnectionListener(Keksturm plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void on(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        KtGame game = this.plugin.getGame();
        event.joinMessage(null);

        KtPlayer known = game.get(player);
        KtPlayer ktPlayer = game.join(player);
        if (!ktPlayer.isLoaded()) {
            UUID uniqueId = player.getUniqueId();
            String name = player.getName();
            Tasks.async(() -> this.plugin.getStatsService().load(uniqueId, name), ktPlayer::setStats);
        }
        this.plugin.getScoreboardHandler().handleJoin(player);

        if (this.plugin.getGamestate().isLobbyPhase()) {
            this.plugin.resetPlayer(player);
            player.setGameMode(GameMode.ADVENTURE);
            player.getInventory().setItem(SLOT_TEAMS, TEAMS);
            player.getInventory().setItem(SLOT_PARTICLES, PARTICLES);
            player.getInventory().setItem(SLOT_LEAVE, LEAVE);
            if (player.hasPermission(ForcemapInventory.PERMISSION)) {
                player.getInventory().setItem(SLOT_FORCEMAP, FORCEMAP);
            }
            MapVote<?> mapVote = this.plugin.getMapVote();
            if (mapVote != null && mapVote.isOpen() && player.hasPermission(Keksturm.MAP_VOTE_PERMISSION)) {
                player.getInventory().setItem(SLOT_MAP_VOTE, MapVote.HOTBAR_ITEM);
            }
            Location spawn = this.plugin.getWaitingLobby().getSpawn();
            if (spawn != null) {
                player.teleport(spawn);
            }
            event.joinMessage(GamePlayers.joinMessage(player));
            this.plugin.getScoreboardHandler().updatePlayers();
            this.plugin.checkLobbyState();
            this.plugin.getPartyTeams().handleJoin(player);
            return;
        }

        // a player of a team is back
        KtTeam team = known != null && !known.isSpectator() ? known.getTeam() : null;
        if (this.plugin.getGamestate() == Gamestate.INGAME && team != null) {
            event.joinMessage(GamePlayers.joinMessage(player));
            this.plugin.rejoin(player, ktPlayer, team);
            this.plugin.getScoreboardHandler().setTeam(player, team);
            return;
        }
        this.plugin.makeSpectator(player);
    }

    @EventHandler
    public void on(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        KtGame game = this.plugin.getGame();
        KtPlayer ktPlayer = game.get(player);
        KtTeam team = game.getTeam(player);

        event.quitMessage(this.plugin.getGamestate().isLobbyPhase() || team != null ? GamePlayers.quitMessage(player) : null);
        this.plugin.getScoreboardHandler().handleQuit(player);
        if (this.plugin.getMapVote() != null) {
            this.plugin.getMapVote().remove(player.getUniqueId());
        }
        this.plugin.getTraderGui().remove(player);
        this.plugin.getWitchGui().remove(player);
        this.plugin.getBankerGui().remove(player);
        this.plugin.getBuilderGui().remove(player);

        if (this.plugin.getGamestate().isLobbyPhase()) {
            // the team slot is free again
            game.remove(player);
            if (ktPlayer != null && ktPlayer.getTeam() != null) {
                this.plugin.getTeamSelector().update(ktPlayer.getTeam());
            }
            this.plugin.getScoreboardHandler().updatePlayers();
            this.plugin.checkLobbyState();
            return;
        }

        if (ktPlayer != null && this.plugin.getGamestate() == Gamestate.INGAME && team != null) {
            // stays in the team and continues with this inventory after a rejoin
            ktPlayer.cancelTeleport();
            ktPlayer.saveInventory(player);
            // the leaving player still counts as online during this event
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (this.plugin.getGamestate() == Gamestate.INGAME && team.isAbandoned()) {
                    Bukkit.broadcast(Messages.info(Keksturm.PREFIX, "Alle Spieler aus ", team.getDisplayName(),
                            " haben die Runde verlassen, ihre Maschinen produzieren nur noch die Hälfte"));
                }
            });
        }

        Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (Bukkit.getOnlinePlayers().isEmpty() && !this.plugin.getGamestate().isLobbyPhase()) {
                Bukkit.getServer().shutdown();
            }
        });
    }
}
