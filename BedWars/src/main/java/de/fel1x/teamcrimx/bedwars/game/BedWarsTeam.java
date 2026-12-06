package de.fel1x.teamcrimx.bedwars.game;

import net.kyori.adventure.audience.Audience;
import de.fel1x.teamcrimx.bedwars.arena.TeamConfig;
import de.fel1x.teamcrimx.crimxpaper.game.team.SelectableTeam;
import org.bukkit.inventory.ItemStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;

/**
 * A team of the round.
 */
public final class BedWarsTeam implements SelectableTeam {

    private final TeamColor color;
    private TeamConfig config;
    private final int maxPlayers;
    private final List<Player> members = new ArrayList<>();
    private final Inventory teamChest;
    private boolean bedAlive = true;
    private boolean eliminated;

    public BedWarsTeam(TeamColor color, TeamConfig config, int maxPlayers) {
        this.color = color;
        this.config = config;
        this.maxPlayers = maxPlayers;
        this.teamChest = Bukkit.createInventory(null, 27, Component.text().append(Component.text("● Teamkiste ", NamedTextColor.DARK_GRAY))
                .append(this.getDisplayName()).build());
    }

    public TeamColor getColor() {
        return this.color;
    }

    public TeamConfig getConfig() {
        return this.config;
    }

    /** Another map was forced: same color, new positions */
    public void setConfig(TeamConfig config) {
        this.config = config;
    }

    public int getFreeSlots() {
        return this.maxPlayers - this.members.size();
    }

    public int getMaxPlayers() {
        return this.maxPlayers;
    }

    /** @return the online members, for messages, titles and sounds to the team only */
    public Audience audience() {
        return Audience.audience(this.members.stream().filter(Player::isOnline).toList());
    }

    /** @return everybody who joined the team, also eliminated players */
    public List<Player> getMembers() {
        return this.members;
    }

    @Override
    public ItemStack getIcon() {
        return new ItemStack(this.color.getWool(), Math.max(1, this.members.size()));
    }

    public boolean isBedAlive() {
        return this.bedAlive;
    }

    public void setBedAlive(boolean bedAlive) {
        this.bedAlive = bedAlive;
    }

    public boolean isEliminated() {
        return this.eliminated;
    }

    public void setEliminated(boolean eliminated) {
        this.eliminated = eliminated;
    }

    public Inventory getTeamChest() {
        return this.teamChest;
    }

    /** {@code Team Rot} in the team color */
    public Component getDisplayName() {
        return Component.text("Team " + this.color.getDisplayName(), this.color.getTextColor());
    }

    /** {@code Rot} in the team color */
    public Component getShortName() {
        return Component.text(this.color.getDisplayName(), this.color.getTextColor());
    }
}
