package de.fel1x.teamcrimx.crimxlobby.setup;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.spawn.Spawn;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.crimxpaper.world.SetupMarkers;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The setup of the lobby: one menu with every position, whether it is set and where. Left click
 * sets a position to where the admin stands, right click teleports there, shift + right click
 * removes it. NPCs are spawned again right away, floating markers show all positions.
 */
public final class LobbySetup {

    private static final int BUTTON_ROW = 6;

    private final CrimxLobby plugin;
    private final Gui gui;
    private final SetupMarkers markers = new SetupMarkers();
    private final Map<Spawn, int[]> slots = new EnumMap<>(Spawn.class);
    private boolean markersShown;

    public LobbySetup(CrimxLobby plugin) {
        this.plugin = plugin;
        this.gui = Gui.gui().title(Component.text("● Lobby-Setup")).rows(6).disableAllInteractions().create();
        this.gui.getFiller().fill(new GuiItem(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName(Component.empty()).toItemStack()));

        // one row per category, the label in front
        int row = 2;
        for (Spawn.Category category : Spawn.Category.values()) {
            this.gui.setItem(row, 1, new GuiItem(new ItemBuilder(Material.OAK_SIGN)
                    .setName(Messages.itemName(category.displayName(), NamedTextColor.AQUA)).toItemStack()));
            int column = 2;
            for (Spawn spawn : Spawn.values()) {
                if (spawn.category() == category) {
                    this.slots.put(spawn, new int[]{row, column++});
                }
            }
            row++;
        }
        Arrays.stream(Spawn.values()).forEach(this::updateItem);
        this.updateButtons();
    }

    public void open(Player player) {
        this.gui.open(player);
    }

    // ---------------------------------------------------------------- actions

    /** Sets a position to where the player stands */
    public void set(Player player, Spawn spawn) {
        if (!this.plugin.getSpawnManager().save(spawn, player.getLocation())) {
            player.sendMessage(Messages.error(Prefix.LOBBY, "Die Position konnte nicht gespeichert werden"));
            return;
        }
        player.sendMessage(Messages.success(Prefix.LOBBY, Messages.hl(spawn.displayName()), " wurde gesetzt"));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.5f);
        this.changed(spawn);
    }

    public void teleport(Player player, Spawn spawn) {
        Location location = this.plugin.getSpawnManager().get(spawn);
        if (location == null) {
            player.sendMessage(Messages.error(Prefix.LOBBY, Messages.hl(spawn.displayName()), " ist noch nicht gesetzt"));
            return;
        }
        player.teleportAsync(location);
    }

    public void remove(Player player, Spawn spawn) {
        if (this.plugin.getSpawnManager().get(spawn) == null) {
            player.sendMessage(Messages.error(Prefix.LOBBY, Messages.hl(spawn.displayName()), " ist nicht gesetzt"));
            return;
        }
        if (!this.plugin.getSpawnManager().remove(spawn)) {
            player.sendMessage(Messages.error(Prefix.LOBBY, "Die Position konnte nicht entfernt werden"));
            return;
        }
        player.sendMessage(Messages.info(Prefix.LOBBY, Messages.hl(spawn.displayName()), " wurde entfernt"));
        this.changed(spawn);
    }

    public void toggleMarkers(Player player) {
        this.markersShown = !this.markersShown;
        this.refreshMarkers();
        this.updateButtons();
        player.sendMessage(Messages.info(Prefix.LOBBY, this.markersShown ? "Markierungen werden angezeigt" : "Markierungen ausgeblendet"));
    }

    public void respawnNpcs(Player player) {
        this.plugin.getNpcs().respawn();
        player.sendMessage(Messages.success(Prefix.LOBBY, "Die NPCs wurden neu gespawnt"));
    }

    /** Lists the positions that are still missing */
    public void check(Player player) {
        List<Spawn> missing = this.missing();
        if (missing.isEmpty()) {
            player.sendMessage(Messages.success(Prefix.LOBBY, "Alle Positionen sind gesetzt"));
            return;
        }
        player.sendMessage(Messages.info(Prefix.LOBBY, "Es fehlen noch ", Messages.hl(missing.size() + " Positionen"), ":"));
        for (Spawn spawn : missing) {
            player.sendMessage(Component.text().append(Prefix.BULLET)
                    .append(Messages.join(NamedTextColor.GRAY, Messages.hl(spawn.displayName()), Prefix.SEPARATOR, spawn.category().displayName()))
                    .build());
        }
    }

    /** Removes the markers (plugin disable) */
    public void close() {
        this.markers.clear();
    }

    // ---------------------------------------------------------------- internals

    private void changed(Spawn spawn) {
        if (spawn.category() == Spawn.Category.NPC) {
            this.plugin.getNpcs().respawn();
        }
        this.updateItem(spawn);
        this.updateButtons();
        this.refreshMarkers();
    }

    private List<Spawn> missing() {
        List<Spawn> missing = new ArrayList<>();
        for (Spawn spawn : Spawn.values()) {
            if (!spawn.isOptional() && this.plugin.getSpawnManager().get(spawn) == null) {
                missing.add(spawn);
            }
        }
        return missing;
    }

    private void refreshMarkers() {
        this.markers.clear();
        if (!this.markersShown) {
            return;
        }
        for (Spawn spawn : Spawn.values()) {
            Location location = this.plugin.getSpawnManager().get(spawn);
            if (location != null) {
                // NPCs already carry a name, their marker goes above it
                Location at = spawn.category() == Spawn.Category.NPC ? location.clone().add(0, 2.4, 0) : location;
                this.markers.show(at, Messages.join(NamedTextColor.GRAY, Messages.text(spawn.displayName(), NamedTextColor.YELLOW),
                        Prefix.SEPARATOR, spawn.category().displayName()));
            }
        }
    }

    private void updateItem(Spawn spawn) {
        Location location = this.plugin.getSpawnManager().get(spawn);
        NamedTextColor color = location != null ? NamedTextColor.GREEN : spawn.isOptional() ? NamedTextColor.GRAY : NamedTextColor.RED;

        List<Component> lore = new ArrayList<>();
        lore.add(Component.empty());
        lore.add(Messages.join(NamedTextColor.GRAY, "Status", Prefix.SEPARATOR, location != null ? Messages.text("gesetzt", NamedTextColor.GREEN)
                : spawn.isOptional() ? Messages.text("optional", NamedTextColor.GRAY) : Messages.text("fehlt", NamedTextColor.RED)));
        if (location != null) {
            lore.add(Messages.join(NamedTextColor.GRAY, "Welt", Prefix.SEPARATOR, Messages.hl(location.getWorld().getName())));
            lore.add(Messages.join(NamedTextColor.GRAY, "Position", Prefix.SEPARATOR,
                    Messages.hl(location.getBlockX() + " " + location.getBlockY() + " " + location.getBlockZ())));
        }
        lore.add(Component.empty());
        lore.add(action("Linksklick", "Hier setzen"));
        if (location != null) {
            lore.add(action("Rechtsklick", "Hinteleportieren"));
            lore.add(action("Shift-Rechtsklick", "Entfernen"));
        }

        int[] slot = this.slots.get(spawn);
        this.gui.updateItem(slot[0], slot[1], new GuiItem(new ItemBuilder(spawn.icon())
                .setName(Messages.itemName(spawn.displayName(), color))
                .setLore(lore).addGlow(location != null).toItemStack(), event -> this.click(event, spawn)));
    }

    private void click(InventoryClickEvent event, Spawn spawn) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.isShiftClick() && event.isRightClick()) {
            this.remove(player, spawn);
        } else if (event.isRightClick()) {
            player.closeInventory();
            this.teleport(player, spawn);
        } else {
            this.set(player, spawn);
        }
    }

    private void updateButtons() {
        this.gui.updateItem(BUTTON_ROW, 3, new GuiItem(new ItemBuilder(Material.NAME_TAG)
                .setName(Messages.itemName("Markierungen", NamedTextColor.YELLOW))
                .setLore(Messages.join(NamedTextColor.GRAY, "Status", Prefix.SEPARATOR, this.markersShown
                        ? Messages.text("sichtbar", NamedTextColor.GREEN) : Messages.text("ausgeblendet", NamedTextColor.RED)))
                .addGlow(this.markersShown).toItemStack(), event -> {
            if (event.getWhoClicked() instanceof Player player) {
                this.toggleMarkers(player);
            }
        }));

        List<Spawn> missing = this.missing();
        this.gui.updateItem(BUTTON_ROW, 5, new GuiItem(new ItemBuilder(missing.isEmpty() ? Material.LIME_DYE : Material.RED_DYE)
                .setName(Messages.itemName(missing.isEmpty() ? "Alles eingerichtet" : missing.size() + " Positionen fehlen",
                        missing.isEmpty() ? NamedTextColor.GREEN : NamedTextColor.RED))
                .setLore(Messages.item("Klicke für die Liste im Chat", NamedTextColor.GRAY)).toItemStack(), event -> {
            if (event.getWhoClicked() instanceof Player player) {
                player.closeInventory();
                this.check(player);
            }
        }));

        this.gui.updateItem(BUTTON_ROW, 7, new GuiItem(new ItemBuilder(Material.VILLAGER_SPAWN_EGG)
                .setName(Messages.itemName("NPCs neu spawnen", NamedTextColor.GOLD))
                .setLore(Messages.item("Passiert beim Setzen eines NPCs automatisch", NamedTextColor.GRAY)).toItemStack(), event -> {
            if (event.getWhoClicked() instanceof Player player) {
                this.respawnNpcs(player);
            }
        }));
    }

    private static Component action(String click, String what) {
        return Messages.join(NamedTextColor.GRAY, click, " ", Messages.text("» ", NamedTextColor.DARK_GRAY), Messages.text(what, NamedTextColor.YELLOW));
    }

    /** @return the position with that name, also by its display name, {@code null} if unknown */
    public static @Nullable Spawn parse(String name) {
        for (Spawn spawn : Spawn.values()) {
            if (spawn.name().equalsIgnoreCase(name) || spawn.displayName().equalsIgnoreCase(name)) {
                return spawn;
            }
        }
        return null;
    }
}
