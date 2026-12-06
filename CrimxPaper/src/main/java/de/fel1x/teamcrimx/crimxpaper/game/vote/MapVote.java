package de.fel1x.teamcrimx.crimxpaper.game.vote;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Map vote of the waiting lobby. The current (random) map and a few others are offered; only
 * players with the permission may vote. The game ends the vote shortly before the maps are locked
 * ({@link #finish()}) and swaps the map if another one won. A forcemap cancels the vote.
 * Main thread only.
 *
 * @param <M> the maps of the game
 */
public final class MapVote<M> {

    public static final ItemStack HOTBAR_ITEM = new ItemBuilder(Material.MAP)
            .setName(Messages.itemName("Map-Voting", NamedTextColor.GOLD)).toItemStack();

    private final Component prefix;
    private final Audience audience;
    private final String permission;
    private final Function<M, String> name;
    private final Function<M, String> builder;
    private final Voting<M> voting;
    private final Gui gui;
    private final Map<M, Integer> columns = new HashMap<>();
    private final Map<M, Integer> shownVotes = new HashMap<>();
    private boolean open = true;

    /**
     * @param options the maps to choose from, the first one is the current map (kept without votes)
     */
    public MapVote(Component prefix, String permission, List<M> options, Function<M, String> name, Function<M, String> builder) {
        this(prefix, permission, options, name, builder, Bukkit.getServer());
    }

    /**
     * @param audience who hears the result, e.g. the players of a match
     */
    public MapVote(Component prefix, String permission, List<M> options, Function<M, String> name, Function<M, String> builder,
                   Audience audience) {
        this.prefix = prefix;
        this.audience = audience;
        this.permission = permission;
        this.name = name;
        this.builder = builder;
        this.voting = new Voting<>(options, options.getFirst());
        this.gui = Gui.gui().title(Component.text("● Map-Voting")).rows(3).disableAllInteractions().create();
        this.gui.getFiller().fill(new GuiItem(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName(Component.empty()).toItemStack()));

        // centered in the middle row
        int column = 5 - options.size() / 2;
        for (M option : options) {
            this.columns.put(option, column++);
            if (column == 5 && options.size() % 2 == 0) {
                column++;
            }
        }
        this.refresh();
    }

    /**
     * @return the current map and up to {@code max - 1} random other maps, {@code null} if there is
     * nothing to choose (fewer than two maps)
     */
    public static <M> @Nullable List<M> candidates(M current, List<M> others, int max) {
        List<M> shuffled = new ArrayList<>(others);
        shuffled.remove(current);
        Collections.shuffle(shuffled);
        List<M> options = new ArrayList<>();
        options.add(current);
        options.addAll(shuffled.subList(0, Math.clamp(max - 1, 0, shuffled.size())));
        return options.size() > 1 ? options : null;
    }

    public boolean isOpen() {
        return this.open;
    }

    public void open(Player player) {
        if (!this.open) {
            player.sendMessage(Messages.error(this.prefix, "Die Map-Abstimmung ist bereits beendet"));
            return;
        }
        if (!player.hasPermission(this.permission)) {
            player.sendMessage(Messages.error(this.prefix, "Du kannst nicht über die Map abstimmen"));
            return;
        }
        this.gui.open(player);
    }

    public void remove(UUID uniqueId) {
        if (this.voting.remove(uniqueId) != null && this.open) {
            this.refresh();
        }
    }

    /**
     * Ends the vote and tells everybody which map is played.
     *
     * @return the winning map, {@code null} if the vote was already over
     */
    public @Nullable M finish() {
        if (!this.open) {
            return null;
        }
        this.close();
        M result = this.voting.getResult();
        this.audience.sendMessage(Messages.info(this.prefix, "Die Map-Abstimmung ist beendet. Gespielt wird ",
                Messages.hl(this.name.apply(result)), Messages.text(" (von " + this.builder.apply(result) + ")", NamedTextColor.DARK_GRAY)));
        return result;
    }

    /** Ends the vote without a result, e.g. because a map was forced */
    public void cancel() {
        if (this.open) {
            this.close();
        }
    }

    private void close() {
        this.open = false;
        List<HumanEntity> viewers = new ArrayList<>(this.gui.getInventory().getViewers());
        viewers.forEach(HumanEntity::closeInventory);
    }

    private void vote(Player player, M option) {
        if (!this.open || !player.hasPermission(this.permission)) {
            return;
        }
        M previous = this.voting.vote(player.getUniqueId(), option);
        if (option.equals(previous)) {
            player.sendMessage(Messages.error(this.prefix, "Du hast bereits für ", Messages.hl(this.name.apply(option)), " gestimmt"));
            return;
        }
        player.sendMessage(Messages.success(this.prefix, "Du hast für ", Messages.hl(this.name.apply(option)), " gestimmt"));
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1.2f);
        this.refresh();
    }

    // only maps whose vote count changed get a new item
    private void refresh() {
        M leading = this.voting.getLeading();
        for (M option : this.voting.getOptions()) {
            int votes = this.voting.getVotes(option);
            // the leading map is shown filled, so the count of the leader has to be part of the key
            int key = option.equals(leading) ? -1 - votes : votes;
            Integer shown = this.shownVotes.put(option, key);
            if (shown != null && shown == key) {
                continue;
            }
            ItemStack item = new ItemBuilder(option.equals(leading) ? Material.FILLED_MAP : Material.MAP, Math.clamp(votes, 1, 64))
                    .setName(Messages.itemName(this.name.apply(option), NamedTextColor.YELLOW))
                    .setLore(Component.empty(),
                            Messages.join(NamedTextColor.GRAY, "Erbauer", Prefix.SEPARATOR, Messages.hl(this.builder.apply(option))),
                            Messages.join(NamedTextColor.GRAY, "Stimmen", Prefix.SEPARATOR, Messages.text(votes, NamedTextColor.GREEN)),
                            Component.empty(),
                            Messages.join(NamedTextColor.GRAY, "Klicke zum ", Messages.text("Abstimmen", NamedTextColor.GREEN)))
                    .toItemStack();
            this.gui.updateItem(2, this.columns.get(option), new GuiItem(item, event -> {
                if (event.getWhoClicked() instanceof Player player) {
                    this.vote(player, option);
                }
            }));
        }
    }
}
