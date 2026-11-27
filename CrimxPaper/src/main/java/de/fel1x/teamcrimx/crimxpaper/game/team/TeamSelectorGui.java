package de.fel1x.teamcrimx.crimxpaper.game.team;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The team selection of a waiting lobby. One inventory for all players; only the icon of a team
 * whose members changed is redrawn.
 *
 * @param <T> team type of the game
 */
public final class TeamSelectorGui<T extends SelectableTeam> {

    /** The game side of the selection */
    public interface Handler<T> {

        /** @return the team the player is in, {@code null} without team (or if the player is unknown) */
        @Nullable T getTeam(Player player);

        /** @return {@code false} if the player may not choose (unknown player) */
        default boolean isKnown(Player player) {
            return true;
        }

        /** @return {@code true} once teams can no longer be changed */
        boolean isLocked();

        /** Puts the player into the team; scoreboards etc. are updated here */
        void setTeam(Player player, T team);
    }

    private final Component prefix;
    private final Handler<T> handler;
    private List<T> teams = List.of();
    private Gui gui;

    public TeamSelectorGui(Component prefix, Handler<T> handler, List<T> teams) {
        this.prefix = prefix;
        this.handler = handler;
        this.rebuild(teams);
    }

    /**
     * Creates the inventory for another set of teams (e.g. after a map change).
     */
    public void rebuild(List<T> teams) {
        if (this.gui != null) {
            List.copyOf(this.gui.getInventory().getViewers()).forEach(viewer -> viewer.closeInventory());
        }
        this.teams = List.copyOf(teams);
        this.gui = Gui.gui().title(Component.text("● Wähle dein Team")).rows(Math.max(1, Math.min(6, (teams.size() + 8) / 9)))
                .disableAllInteractions().create();
        this.teams.forEach(this::update);
    }

    public void open(Player player) {
        this.gui.open(player);
    }

    /** Redraws the icon of a team after its members changed */
    public void update(@Nullable T team) {
        int slot = team != null ? this.teams.indexOf(team) : -1;
        if (slot < 0) {
            return;
        }
        List<Component> lore = new ArrayList<>();
        lore.add(Component.empty());
        for (int i = 0; i < team.getMaxPlayers(); i++) {
            Component member = i < team.getMembers().size() ? team.getMembers().get(i).displayName()
                    : Component.text("-", NamedTextColor.DARK_GRAY);
            lore.add(Messages.join(NamedTextColor.GRAY, "» ", member));
        }
        lore.add(Component.empty());
        lore.add(Messages.join(NamedTextColor.GRAY, "Klicke, um ", team.getDisplayName(), " beizutreten"));

        ItemStack item = new ItemBuilder(team.getIcon())
                .setName(Messages.join(NamedTextColor.GRAY, team.getDisplayName(),
                        " (" + team.getMembers().size() + "/" + team.getMaxPlayers() + ")"))
                .setLore(lore).addFlags(org.bukkit.inventory.ItemFlag.HIDE_DYE).toItemStack();

        this.gui.updateItem(slot, new GuiItem(item, event -> {
            if (event.getWhoClicked() instanceof Player player) {
                this.join(player, team);
            }
        }));
    }

    private void join(Player player, T team) {
        player.closeInventory();
        if (!this.handler.isKnown(player) || this.handler.isLocked()) {
            player.sendMessage(Messages.error(this.prefix, "Du kannst dein Team nicht mehr wechseln"));
            return;
        }
        T previous = this.handler.getTeam(player);
        if (previous == team) {
            player.sendMessage(Messages.error(this.prefix, "Du bist bereits in diesem Team"));
            return;
        }
        if (team.isFull()) {
            player.sendMessage(Messages.error(this.prefix, "Dieses Team ist bereits voll"));
            return;
        }

        this.handler.setTeam(player, team);
        this.update(previous);
        this.update(team);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
        player.sendMessage(Messages.info(this.prefix, "Du bist nun in ", team.getDisplayName()));
    }
}
