package de.fel1x.teamcrimx.mlgwars.listener;

import de.dytanic.cloudnet.ext.cloudperms.bukkit.BukkitCloudNetCloudPermissionsPlugin;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.Data;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.enums.Spawns;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.utils.WinDetection;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

public class ConnectionListener implements Listener {

    private final MlgWars mlgWars;

    public ConnectionListener(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
    }

    @EventHandler
    public void on(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Data data = this.mlgWars.getData();
        GamePlayer gamePlayer = new GamePlayer(this.mlgWars, player);

        event.joinMessage(null);
        gamePlayer.reset();
        gamePlayer.load();

        switch (this.mlgWars.getGamestateHandler().getGamestate()) {
            case IDLE, LOBBY -> {
                data.getPlayers().add(player);
                gamePlayer.setJoinItems();
                gamePlayer.teleport(Spawns.LOBBY);
                this.mlgWars.getScoreboardHandler().setLobbyScoreboard(player);
                BukkitCloudNetCloudPermissionsPlugin.getInstance().updateNameTags(player);

                event.joinMessage(Component.text().append(Component.text("» ", NamedTextColor.DARK_GRAY))
                        .append(player.displayName())
                        .append(Component.text(" hat das Spiel betreten", NamedTextColor.GRAY)).build());
                this.mlgWars.checkLobbyState();
            }
            case DELAY, PREGAME, INGAME -> {
                gamePlayer.activateSpectatorMode();
                gamePlayer.teleport(Spawns.SPECTATOR);
                this.mlgWars.getScoreboardHandler().setIngameScoreboard(player);
                this.mlgWars.getScoreboardHandler().addTeamViewer(player);
            }
            case ENDING -> {
                player.sendMessage(Messages.info(Prefix.MLGWARS, "Das Spiel ist bereits vorbei"));
                gamePlayer.teleport(Spawns.LOBBY);
            }
        }
    }

    @EventHandler
    public void on(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Data data = this.mlgWars.getData();
        GamePlayer gamePlayer = data.getGamePlayers().get(player.getUniqueId());
        event.quitMessage(null);
        if (gamePlayer == null) {
            return;
        }

        boolean wasPlaying = gamePlayer.isPlayer();
        if (wasPlaying) {
            event.quitMessage(Component.text().append(Component.text("« ", NamedTextColor.DARK_GRAY))
                    .append(player.displayName())
                    .append(Component.text(" hat das Spiel verlassen", NamedTextColor.GRAY)).build());
        }

        this.mlgWars.getGameTypeVoteInventory().quit(player);
        this.mlgWars.getKitInventory().invalidate(player);
        this.mlgWars.getScoreboardHandler().remove(player);
        this.mlgWars.getScoreboardHandler().removeTeamViewer(player);

        if (this.mlgWars.getGamestateHandler().isLobbyPhase()) {
            int team = gamePlayer.getPlayerMlgWarsTeamId();
            gamePlayer.leaveTeam();
            this.mlgWars.getTeamInventory().update(team);
            data.getPlayers().remove(player);
            data.getGamePlayers().remove(player.getUniqueId());
            this.mlgWars.checkLobbyState();
            return;
        }

        if (wasPlaying && this.mlgWars.getGamestateHandler().isRunning()) {
            this.dropInventory(player);
            this.mlgWars.getGameType().quit(player);
            WinDetection.eliminate(this.mlgWars, gamePlayer);
            this.mlgWars.getSpectatorInventory().refresh();
        }

        gamePlayer.disableKit();
        data.getPlayers().remove(player);
        data.getSpectators().remove(player);
        data.getGamePlayers().remove(player.getUniqueId());

        // an empty server which already started a round is of no use anymore
        Bukkit.getScheduler().runTask(this.mlgWars, () -> {
            if (Bukkit.getOnlinePlayers().isEmpty()) {
                Bukkit.getServer().shutdown();
            }
        });
    }

    private void dropInventory(Player player) {
        Location location = player.getLocation();
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && !item.getType().isAir()) {
                location.getWorld().dropItemNaturally(location, item);
            }
        }
        int experience = player.getTotalExperience();
        if (experience > 0) {
            location.getWorld().spawn(location, ExperienceOrb.class, orb -> orb.setExperience(experience));
        }
        player.getInventory().clear();
    }
}
