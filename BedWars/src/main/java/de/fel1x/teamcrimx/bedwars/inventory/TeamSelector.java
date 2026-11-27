package de.fel1x.teamcrimx.bedwars.inventory;

import de.fel1x.teamcrimx.bedwars.BedWars;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Team selection in the waiting lobby. Exists once for all players; only the slot of a changed
 * team is redrawn.
 */
public final class TeamSelector {

    private final BedWars bedWars;
    private final Gui gui;

    public TeamSelector(BedWars bedWars) {
        this.bedWars = bedWars;
        List<BedWarsTeam> teams = bedWars.getGame().getTeams();
        this.gui = Gui.gui().title(Component.text("● Wähle dein Team")).rows(Math.max(1, (teams.size() + 8) / 9))
                .disableAllInteractions().create();
        teams.forEach(this::update);
    }

    public void open(Player player) {
        this.gui.open(player);
    }

    public void update(BedWarsTeam team) {
        List<Component> lore = new ArrayList<>();
        lore.add(Component.empty());
        for (int i = 0; i < team.getMaxPlayers(); i++) {
            Component member = i < team.getMembers().size() ? team.getMembers().get(i).displayName()
                    : Component.text("-", NamedTextColor.DARK_GRAY);
            lore.add(Messages.join(NamedTextColor.GRAY, "» ", member));
        }
        lore.add(Component.empty());
        lore.add(Messages.join(NamedTextColor.GRAY, "Klicke, um ", team.getDisplayName(), " beizutreten"));

        ItemStack item = new ItemBuilder(team.getColor().getWool())
                .setAmount(Math.max(1, team.getMembers().size()))
                .setName(Messages.join(NamedTextColor.GRAY, team.getDisplayName(),
                        " (" + team.getMembers().size() + "/" + team.getMaxPlayers() + ")"))
                .setLore(lore).toItemStack();

        int slot = this.bedWars.getGame().getTeams().indexOf(team);
        this.gui.updateItem(slot, new GuiItem(item, event -> {
            if (event.getWhoClicked() instanceof Player player) {
                this.join(player, team);
            }
        }));
    }

    private void join(Player player, BedWarsTeam team) {
        player.closeInventory();
        BedWarsPlayer bedWarsPlayer = this.bedWars.getGame().get(player);
        if (bedWarsPlayer == null || this.bedWars.isLocked()) {
            player.sendMessage(Messages.error(BedWars.PREFIX, "Du kannst dein Team nicht mehr wechseln"));
            return;
        }
        if (bedWarsPlayer.getTeam() == team) {
            player.sendMessage(Messages.error(BedWars.PREFIX, "Du bist bereits in diesem Team"));
            return;
        }
        if (team.isFull()) {
            player.sendMessage(Messages.error(BedWars.PREFIX, "Dieses Team ist bereits voll"));
            return;
        }
        BedWarsTeam previous = bedWarsPlayer.getTeam();
        bedWarsPlayer.setTeam(team);
        if (previous != null) {
            this.update(previous);
        }
        this.update(team);
        this.bedWars.getScoreboardHandler().setTeam(player, team);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
        player.sendMessage(Messages.info(BedWars.PREFIX, "Du bist nun in ", team.getDisplayName()));
    }
}
