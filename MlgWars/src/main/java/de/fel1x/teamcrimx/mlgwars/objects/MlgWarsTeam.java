package de.fel1x.teamcrimx.mlgwars.objects;

import de.fel1x.teamcrimx.crimxpaper.game.team.SelectableTeam;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * A team of a round. Solo rounds use teams of size one, so the game logic is the same for
 * every mode: a team is out when none of its members is alive.
 */
public final class MlgWarsTeam implements SelectableTeam {

    private final int id;
    private final int maxPlayers;
    private final TextColor color;
    private final List<Player> teamPlayers = new ArrayList<>();
    private final List<Player> alivePlayers = new ArrayList<>();

    /**
     * @param id    index of the team, starting at 0
     * @param color unique color of the team
     */
    public MlgWarsTeam(int id, int maxPlayers, TextColor color) {
        this.id = id;
        this.maxPlayers = maxPlayers;
        this.color = color;
    }

    public int getId() {
        return this.id;
    }

    /** @return the number shown to players ({@code #1, #2, ...}) */
    public int getTeamId() {
        return this.id + 1;
    }

    public int getMaxPlayers() {
        return this.maxPlayers;
    }

    public TextColor getColor() {
        return this.color;
    }

    /** @return members of the team, also those who already died */
    public List<Player> getTeamPlayers() {
        return this.teamPlayers;
    }

    /** @return members who are still in the round (filled when the round starts) */
    public List<Player> getAlivePlayers() {
        return this.alivePlayers;
    }

    public Component getDisplayName() {
        return Component.text("Team #" + this.getTeamId(), this.color);
    }

    @Override
    public List<Player> getMembers() {
        return this.teamPlayers;
    }

    @Override
    public ItemStack getIcon() {
        return new ItemBuilder(Material.LEATHER_BOOTS).setLeatherArmorColor(Color.fromRGB(this.color.value())).toItemStack();
    }
}
