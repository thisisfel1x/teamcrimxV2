package de.fel1x.teamcrimx.crimxpaper.game.team;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * A team which can be chosen in the {@link TeamSelectorGui}.
 */
public interface SelectableTeam {

    /** {@code Team Rot} in the team color */
    Component getDisplayName();

    /** @return the players who chose the team */
    List<Player> getMembers();

    int getMaxPlayers();

    default boolean isFull() {
        return this.getMembers().size() >= this.getMaxPlayers();
    }

    /** @return the icon without name and lore (e.g. wool or dyed boots in the team color) */
    ItemStack getIcon();
}
