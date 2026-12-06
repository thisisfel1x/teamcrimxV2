package de.fel1x.teamcrimx.mlgwars.inventories;

import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.team.TeamSelectorGui;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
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

    private final MlgWarsMatch match;
    private final TeamSelectorGui<MlgWarsTeam> gui;

    public TeamInventory(MlgWarsMatch match) {
        this.match = match;
        this.gui = new TeamSelectorGui<>(Prefix.MLGWARS, new TeamSelectorGui.Handler<>() {
            @Override
            public @Nullable MlgWarsTeam getTeam(Player player) {
                GamePlayer gamePlayer = match.getData().getGamePlayers().get(player.getUniqueId());
                return gamePlayer != null ? match.getData().getGameTeams().get(gamePlayer.getPlayerMlgWarsTeamId()) : null;
            }

            @Override
            public boolean isKnown(Player player) {
                return match.getData().getGamePlayers().containsKey(player.getUniqueId());
            }

            @Override
            public boolean isLocked() {
                return !match.getGamestateHandler().isLobbyPhase();
            }

            @Override
            public void setTeam(Player player, MlgWarsTeam team) {
                match.getData().getGamePlayers().get(player.getUniqueId()).setTeam(team);
            }
        }, new ArrayList<>(match.getData().getGameTeams().values()));
    }

    /** Creates the inventory for the teams of the current map */
    public void rebuild() {
        this.gui.rebuild(new ArrayList<>(this.match.getData().getGameTeams().values()));
    }

    public void open(Player player) {
        this.gui.open(player);
    }

    /** Redraws the icon of a team after its members changed */
    public void update(int teamId) {
        this.gui.update(this.match.getData().getGameTeams().get(teamId));
    }
}
