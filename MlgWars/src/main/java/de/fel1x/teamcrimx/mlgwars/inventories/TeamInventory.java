package de.fel1x.teamcrimx.mlgwars.inventories;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.objects.MlgWarsTeam;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Team selection. One inventory for all players: it is rebuilt when a map is loaded and only
 * the affected team icons are replaced when somebody joins or leaves a team.
 */
public class TeamInventory {

    private final MlgWars mlgWars;
    private Gui gui;

    public TeamInventory(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
        this.rebuild();
    }

    /**
     * Creates the inventory for the teams of the current map.
     */
    public void rebuild() {
        if (this.gui != null) {
            List.copyOf(this.gui.getInventory().getViewers()).forEach(viewer -> viewer.closeInventory());
        }

        int teams = this.mlgWars.getData().getGameTeams().size();
        this.gui = Gui.gui().title(Component.text("● Wähle dein Team")).rows(Math.max(1, (teams + 8) / 9))
                .disableAllInteractions().create();

        for (MlgWarsTeam team : this.mlgWars.getData().getGameTeams().values()) {
            this.gui.setItem(team.getId(), new GuiItem(team.getGUIItemStack(), event -> {
                if (event.getWhoClicked() instanceof Player player) {
                    this.join(player, team);
                }
            }));
        }
    }

    public void open(Player player) {
        this.gui.open(player);
    }

    /**
     * Redraws the icon of a team after its members changed.
     */
    public void update(int teamId) {
        MlgWarsTeam team = this.mlgWars.getData().getGameTeams().get(teamId);
        if (team != null) {
            this.gui.updateItem(teamId, team.getGUIItemStack());
        }
    }

    private void join(Player player, MlgWarsTeam team) {
        player.closeInventory();
        GamePlayer gamePlayer = this.mlgWars.getData().getGamePlayers().get(player.getUniqueId());
        if (gamePlayer == null || !this.mlgWars.getGamestateHandler().isLobbyPhase()
                || gamePlayer.getPlayerMlgWarsTeamId() == team.getId()) {
            return;
        }
        if (team.isFull()) {
            player.sendMessage(Messages.info(Prefix.MLGWARS, team.getDisplayName(), " ist bereits voll"));
            return;
        }

        int previous = gamePlayer.getPlayerMlgWarsTeamId();
        gamePlayer.setTeam(team);
        this.update(previous);
        this.update(team.getId());

        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
        player.sendMessage(Messages.info(Prefix.MLGWARS, "Du bist nun in ",
                Messages.text("Team #" + team.getTeamId(), NamedTextColor.GREEN)));
    }
}
