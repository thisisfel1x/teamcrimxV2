package de.fel1x.teamcrimx.mlgwars.inventories;

import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.team.TeamSelectorGui;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.objects.MlgWarsTeam;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;

/**
 * Team selection ({@link TeamSelectorGui}). Rebuilt when a map is loaded, otherwise only the
 * icons of changed teams are redrawn.
 */
public class TeamInventory {

    private final MlgWars mlgWars;
    private final TeamSelectorGui<MlgWarsTeam> gui;

    public TeamInventory(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
        this.gui = new TeamSelectorGui<>(Prefix.MLGWARS, new TeamSelectorGui.Handler<>() {
            @Override
            public @Nullable MlgWarsTeam getTeam(Player player) {
                GamePlayer gamePlayer = mlgWars.getData().getGamePlayers().get(player.getUniqueId());
                return gamePlayer != null ? mlgWars.getData().getGameTeams().get(gamePlayer.getPlayerMlgWarsTeamId()) : null;
            }

            @Override
            public boolean isKnown(Player player) {
                return mlgWars.getData().getGamePlayers().containsKey(player.getUniqueId());
            }

            @Override
            public boolean isLocked() {
                return !mlgWars.getGamestateHandler().isLobbyPhase();
            }

            @Override
            public void setTeam(Player player, MlgWarsTeam team) {
                mlgWars.getData().getGamePlayers().get(player.getUniqueId()).setTeam(team);
            }
        }, new ArrayList<>(mlgWars.getData().getGameTeams().values()));
    }

    /** Creates the inventory for the teams of the current map */
    public void rebuild() {
        this.gui.rebuild(new ArrayList<>(this.mlgWars.getData().getGameTeams().values()));
    }

    public void open(Player player) {
        this.gui.open(player);
    }

    /** Redraws the icon of a team after its members changed */
    public void update(int teamId) {
        this.gui.update(this.mlgWars.getData().getGameTeams().get(teamId));
    }
}
