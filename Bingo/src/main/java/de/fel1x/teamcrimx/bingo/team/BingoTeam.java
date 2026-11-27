package de.fel1x.teamcrimx.bingo.team;

import de.fel1x.teamcrimx.crimxpaper.game.team.SelectableTeam;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import de.fel1x.teamcrimx.bingo.item.BingoCard;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;

/**
 * A team of a round with its members, its progress on the bingo card and its shared backpack.
 */
public final class BingoTeam implements SelectableTeam {

    private static final int BACKPACK_SIZE = 27;

    private final int id;
    private final TeamColor color;
    private final int maxPlayers;
    private final List<Player> members = new ArrayList<>();
    private final boolean[] found = new boolean[BingoCard.SIZE];
    private final Inventory backpack;

    public BingoTeam(int id, TeamColor color, int maxPlayers) {
        this.id = id;
        this.color = color;
        this.maxPlayers = maxPlayers;
        this.backpack = Bukkit.createInventory(null, BACKPACK_SIZE,
                Component.text().append(Component.text("● Backpack ", NamedTextColor.DARK_GRAY))
                        .append(this.getDisplayName()).build());
    }

    public int getId() {
        return this.id;
    }

    public TeamColor getColor() {
        return this.color;
    }

    public int getMaxPlayers() {
        return this.maxPlayers;
    }

    public List<Player> getMembers() {
        return this.members;
    }

    @Override
    public ItemStack getIcon() {
        return new ItemBuilder(Material.LEATHER_BOOTS).setLeatherArmorColor(this.color.getBukkitColor()).toItemStack();
    }

    public boolean isEmpty() {
        return this.members.isEmpty();
    }

    /** {@code Team Rot} in the team color */
    public Component getDisplayName() {
        return Component.text("Team " + this.color.getDisplayName(), this.color.getTextColor());
    }

    /** {@code Rot} in the team color */
    public Component getShortName() {
        return Messages.text(this.color.getDisplayName(), this.color.getTextColor());
    }

    public Inventory getBackpack() {
        return this.backpack;
    }

    public boolean hasFound(int index) {
        return this.found[index];
    }

    /**
     * @return {@code false} if the item was found before
     */
    public boolean markFound(int index) {
        if (this.found[index]) {
            return false;
        }
        this.found[index] = true;
        return true;
    }

    public int getFoundCount() {
        int count = 0;
        for (boolean value : this.found) {
            if (value) {
                count++;
            }
        }
        return count;
    }

    public boolean hasFoundAll() {
        return this.getFoundCount() == BingoCard.SIZE;
    }
}
