package de.fel1x.teamcrimx.mlgwars.inventories;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import dev.triumphteam.gui.guis.PaginatedGui;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Teleporter for spectators. One inventory for all spectators; the head of a player is created
 * once per round and the list is only rebuilt when somebody is eliminated.
 */
public class SpectatorInventory {

    private final MlgWarsMatch match;
    private final PaginatedGui gui;
    private final Map<UUID, ItemStack> heads = new HashMap<>();
    private boolean dirty = true;

    public SpectatorInventory(MlgWarsMatch match) {
        this.match = match;
        this.gui = Gui.paginated().title(Component.text("● Spieler beobachten")).rows(3).pageSize(27)
                .disableAllInteractions().create();
    }

    /**
     * Marks the list as outdated - call whenever the living players change.
     */
    public void refresh() {
        this.dirty = true;
        if (!this.gui.getInventory().getViewers().isEmpty()) {
            this.rebuild();
        }
    }

    public void open(Player player) {
        if (this.dirty) {
            this.rebuild();
        }
        this.gui.open(player);
    }

    private void rebuild() {
        this.dirty = false;
        this.gui.clearPageItems();

        for (Player alive : this.match.getData().getPlayers()) {
            GamePlayer gamePlayer = this.match.getData().getGamePlayers().get(alive.getUniqueId());
            ItemStack head = this.heads.computeIfAbsent(alive.getUniqueId(), key -> new ItemBuilder(Material.PLAYER_HEAD)
                    .setSkullProfile(alive.getPlayerProfile())
                    .setName(alive.displayName())
                    .setLore(Messages.join(NamedTextColor.GRAY, "Team ",
                            Messages.text("#" + (gamePlayer.getPlayerMlgWarsTeamId() + 1), NamedTextColor.AQUA)))
                    .toItemStack());

            this.gui.addItem(new GuiItem(head, event -> {
                if (!(event.getWhoClicked() instanceof Player spectator)) {
                    return;
                }
                spectator.closeInventory();
                if (!alive.isOnline() || !this.match.getData().getPlayers().contains(alive)) {
                    spectator.sendMessage(Messages.error(Prefix.MLGWARS, "Dieser Spieler lebt nicht mehr"));
                    return;
                }
                spectator.teleport(alive);
            }));
        }
        this.gui.update();
    }
}
