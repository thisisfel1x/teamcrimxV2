package de.fel1x.teamcrimx.forceitembattle.team;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.game.team.SelectableTeam;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.forceitembattle.game.FibPlayer;
import de.fel1x.teamcrimx.forceitembattle.game.FoundItem;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A team of a round: its members, the shuffled list of items it has to find, its progress and its shared
 * backpack. Members stay in the team when they leave during the round, so they can rejoin.
 */
public final class FibTeam implements SelectableTeam {

    private static final int BACKPACK_SIZE = 27;

    private final int id;
    private final TeamColor color;
    private final int maxPlayers;
    // read by the asynchronous chat
    private final List<FibPlayer> players = new CopyOnWriteArrayList<>();
    private final List<FoundItem> found = new ArrayList<>();
    private final BossBar bossBar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
    private final Inventory backpack;

    private List<Material> items = List.of();
    private int index;

    public FibTeam(int id, TeamColor color, int maxPlayers) {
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

    /** {@code Team Rot} in the team color */
    @Override
    public Component getDisplayName() {
        return Component.text("Team " + this.color.getDisplayName(), this.color.getTextColor());
    }

    /** {@code Rot} in the team color */
    public Component getShortName() {
        return Messages.text(this.color.getDisplayName(), this.color.getTextColor());
    }

    /** @return the online members */
    @Override
    public List<Player> getMembers() {
        return this.players.stream().map(FibPlayer::getPlayer).filter(Objects::nonNull).toList();
    }

    /** @return all members, also those who left during the round */
    public List<FibPlayer> getPlayers() {
        return this.players;
    }

    @Override
    public int getMaxPlayers() {
        return this.maxPlayers;
    }

    @Override
    public boolean isFull() {
        return this.players.size() >= this.maxPlayers;
    }

    public boolean isEmpty() {
        return this.players.isEmpty();
    }

    @Override
    public ItemStack getIcon() {
        return new ItemBuilder(Material.LEATHER_BOOTS).setLeatherArmorColor(this.color.getBukkitColor()).toItemStack();
    }

    // ---------------------------------------------------------------- items

    /**
     * Gives the team its items for the round.
     */
    public void startRound(List<Material> items) {
        this.items = List.copyOf(items);
        this.index = 0;
        this.found.clear();
    }

    /** @return the item the team searches, {@code null} if it found every item (or the round has not started) */
    public @Nullable Material getCurrentItem() {
        return this.index < this.items.size() ? this.items.get(this.index) : null;
    }

    /**
     * Completes the current item and moves on to the next one.
     *
     * @return the completed item, {@code null} if there was none left
     */
    public @Nullable Material complete(boolean joker) {
        Material current = this.getCurrentItem();
        if (current == null) {
            return null;
        }
        this.found.add(new FoundItem(current, System.currentTimeMillis(), joker));
        this.index++;
        return current;
    }

    /** @return completed items in the order they were completed */
    public List<FoundItem> getFound() {
        return Collections.unmodifiableList(this.found);
    }

    /** @return completed items including jokers - the score of the ranking */
    public int getFoundCount() {
        return this.found.size();
    }

    /** @return items the team really found (without jokers) */
    public int getItemsWithoutJokers() {
        return (int) this.found.stream().filter(item -> !item.joker()).count();
    }

    /**
     * @return when the last item was completed - the earlier team wins a tie
     */
    public long getLastFoundTimestamp() {
        return this.found.isEmpty() ? Long.MAX_VALUE : this.found.getLast().timestamp();
    }

    // ---------------------------------------------------------------- shared state

    /** Shows the current item of the team to its members */
    public BossBar getBossBar() {
        return this.bossBar;
    }

    public Inventory getBackpack() {
        return this.backpack;
    }
}
