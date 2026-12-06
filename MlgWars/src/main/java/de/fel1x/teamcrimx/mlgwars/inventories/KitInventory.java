package de.fel1x.teamcrimx.mlgwars.inventories;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.kit.rework.InventoryKitManager;
import de.fel1x.teamcrimx.mlgwars.kit.rework.KitRegistry;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Kit selection and purchase, shared by all matches of the server. The icons exist once per kit
 * and state; the inventory of a player is built on first use and reused until they buy a kit or
 * leave their match.
 */
public class KitInventory {

    private static final ItemStack BUY = new ItemBuilder(Material.GREEN_DYE)
            .setName(Messages.itemName("Kaufen", NamedTextColor.GREEN)).toItemStack();
    private static final ItemStack CANCEL = new ItemBuilder(Material.RED_DYE)
            .setName(Messages.itemName("Abbrechen", NamedTextColor.RED)).toItemStack();
    private static final ItemStack FILLER = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE)
            .setName(Component.empty()).toItemStack();

    private final MlgWars mlgWars;
    private final Map<KitRegistry, ItemStack> boughtIcons = new EnumMap<>(KitRegistry.class);
    private final Map<KitRegistry, ItemStack> lockedIcons = new EnumMap<>(KitRegistry.class);
    private final Map<UUID, Gui> inventories = new HashMap<>();

    public KitInventory(MlgWars mlgWars) {
        this.mlgWars = mlgWars;
        for (KitRegistry kit : KitRegistry.values()) {
            InventoryKitManager.InventoryKit info = mlgWars.getInventoryKitManager().get(kit);
            this.boughtIcons.put(kit, new ItemBuilder(info.getKitMaterial())
                    .setName(Component.text().append(info.getKitName()).append(Component.text(" » ", NamedTextColor.DARK_GRAY))
                            .append(Component.text("gekauft", NamedTextColor.GREEN)).build())
                    .setLore(info.getKitDescription()).toItemStack());
            this.lockedIcons.put(kit, new ItemBuilder(info.getKitMaterial())
                    .setName(Component.text().append(info.getKitName()).append(Component.text(" » ", NamedTextColor.DARK_GRAY))
                            .append(Component.text("nicht gekauft", NamedTextColor.RED)).build())
                    .setLore(info.getKitDescription())
                    .addLoreLine(Messages.join(NamedTextColor.GRAY, "Kosten: ", Messages.hl(info.getKitCost() + " Coins")))
                    .toItemStack());
        }
    }

    public void open(Player player) {
        MlgWarsMatch match = this.mlgWars.getMatch(player);
        GamePlayer gamePlayer = match != null ? match.getData().get(player) : null;
        if (gamePlayer == null || !gamePlayer.isLoaded()) {
            player.sendMessage(Messages.error(Prefix.MLGWARS, "Deine Kits werden noch geladen"));
            return;
        }
        this.inventories.computeIfAbsent(player.getUniqueId(), key -> this.create(player, gamePlayer)).open(player);
    }

    /**
     * Drops the cached inventory of a player (after a purchase or when they leave).
     */
    public void invalidate(Player player) {
        this.inventories.remove(player.getUniqueId());
    }

    private Gui create(Player player, GamePlayer gamePlayer) {
        Gui gui = Gui.gui().title(Component.text("● Wähle dein Kit")).rows(4).disableAllInteractions().create();

        for (KitRegistry kit : KitRegistry.values()) {
            if (gamePlayer.getBoughtKits().contains(kit)) {
                gui.addItem(new GuiItem(this.boughtIcons.get(kit), event -> {
                    player.closeInventory();
                    if (!gamePlayer.getMatch().getGamestateHandler().isLobbyPhase()) {
                        return;
                    }
                    gamePlayer.setSelectedKit(kit);
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.5f);
                    player.sendMessage(Messages.info(Prefix.MLGWARS, "Du nutzt nun das [",
                            this.mlgWars.getInventoryKitManager().get(kit).getKitName(), "] Kit"));
                }));
            } else {
                gui.addItem(new GuiItem(this.lockedIcons.get(kit), event -> this.openConfirm(player, gamePlayer, kit)));
            }
        }
        return gui;
    }

    private void openConfirm(Player player, GamePlayer gamePlayer, KitRegistry kit) {
        Gui gui = Gui.gui().title(Component.text("● Kaufbestätigung")).rows(3).disableAllInteractions().create();
        gui.getFiller().fill(new GuiItem(FILLER));
        gui.setItem(2, 3, new GuiItem(BUY, event -> gamePlayer.unlockKit(kit)));
        gui.setItem(2, 5, new GuiItem(this.lockedIcons.get(kit)));
        gui.setItem(2, 7, new GuiItem(CANCEL, event -> this.open(player)));
        gui.open(player);
    }
}
