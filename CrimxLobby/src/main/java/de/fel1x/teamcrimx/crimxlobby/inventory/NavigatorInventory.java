package de.fel1x.teamcrimx.crimxlobby.inventory;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.spawn.Spawn;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The teleporter. One inventory for all players; the player counts are refreshed once per
 * second, but only while somebody is looking at it and only for entries whose count changed.
 */
public final class NavigatorInventory {

    private static final TextColor COUNT_COLOR = TextColor.color(0xFAEF16);
    private static final Component LEGACY_NOTE = Messages.item("Legacy: Dieser Modus wird nicht mehr aktualisiert", NamedTextColor.RED);

    private final CrimxLobby plugin;
    private final Gui gui;
    private final Map<Navigation, Integer> shownCounts = new EnumMap<>(Navigation.class);

    public NavigatorInventory(CrimxLobby plugin) {
        this.plugin = plugin;
        this.gui = Gui.gui().title(Component.text("● Wähle dein Ziel")).rows(5).disableAllInteractions().create();

        for (Navigation navigation : Navigation.values()) {
            this.setEntry(navigation, plugin.getServiceCache().getOnlineCount(navigation.tasks));
        }
        Bukkit.getScheduler().runTaskTimer(plugin, () -> this.refresh(false), 60L, 20L);
    }

    public void open(Player player) {
        this.refresh(true);
        this.gui.open(player);
    }

    private void refresh(boolean force) {
        if (!force && this.gui.getInventory().getViewers().isEmpty()) {
            return;
        }
        for (Navigation navigation : Navigation.values()) {
            int count = this.plugin.getServiceCache().getOnlineCount(navigation.tasks);
            if (this.shownCounts.get(navigation) != count) {
                this.gui.updateItem(navigation.row, navigation.column, this.createItem(navigation, count));
                this.shownCounts.put(navigation, count);
            }
        }
    }

    private void setEntry(Navigation navigation, int count) {
        this.shownCounts.put(navigation, count);
        this.gui.setItem(navigation.row, navigation.column, new GuiItem(this.createItem(navigation, count), event -> {
            if (event.getWhoClicked() instanceof Player player) {
                player.closeInventory();
                this.plugin.getPlayers().teleport(player, navigation.spawn);
                player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.5f, 1.25f);
            }
        }));
    }

    private ItemStack createItem(Navigation navigation, int count) {
        List<Component> lore = new ArrayList<>();
        if (navigation.description.length > 0) {
            lore.add(Component.empty());
            lore.addAll(List.of(navigation.description));
        }
        lore.add(Component.empty());
        lore.add(Messages.join(NamedTextColor.GRAY, Messages.text("► ", NamedTextColor.DARK_GRAY),
                count == 1 ? "Momentan spielt " : "Momentan spielen ", Messages.text(count + " Spieler", COUNT_COLOR)));
        lore.add(Component.empty());

        return new ItemBuilder(navigation.icon)
                .setName(Messages.itemName(navigation.displayName, navigation.color))
                .setLore(lore).toItemStack();
    }

    private static Component line(Object... parts) {
        return Messages.join(NamedTextColor.GRAY, parts);
    }

    private enum Navigation {
        SPAWN("Spawn", NamedTextColor.YELLOW, 4, 5, Spawn.SPAWN, Material.MAGMA_CREAM,
                new Component[0], "Lobby"),
        MLG_WARS("MlgWars", NamedTextColor.GOLD, 2, 4, Spawn.MLGWARS, Material.TNT_MINECART, new Component[]{
                line("Kämpfe im Himmel mit außergewöhnlichen"),
                line(Messages.hl("Kit-Fähigkeiten"), " und geladener"),
                line(Messages.hl("MLG-Action"), " um den Sieg")
        }, "MlgWars", "TeamMlgWars", "Labor"),
        FLOOR_IS_LAVA("TheFloorIsLava", NamedTextColor.RED, 2, 6, Spawn.FLOOR_IS_LAVA, Material.LAVA_BUCKET, new Component[]{
                line("Erfinde ", Messages.hl("Taktiken"), " und equipe dich,"),
                line("um der steigenden ", Messages.hl("Lava"), " zu entkommen"),
                line("und dich gegen Spieler zu behaupten"),
                Component.empty(), LEGACY_NOTE
        }, "FloorIsLava"),
        BEDWARS("BedWars", NamedTextColor.RED, 2, 5, Spawn.BEDWARS, Material.RED_BED, new Component[]{
                line("Klassisches BedWars mit ", Messages.hl("Bronze"), ","),
                line(Messages.hl("Eisen"), " und ", Messages.hl("Gold"), ". Zerstöre die Betten"),
                line("der anderen Teams und überlebe")
        }, "BedWars"),
        BINGO("Bingo", NamedTextColor.GREEN, 3, 3, Spawn.BINGO, Material.BAMBOO, new Component[]{
                line("Sei mit deinem Team die Ersten,"),
                line("welche alle ", Messages.hl("9 Items"), " gesammelt,"),
                line("gecraftet oder verzaubert haben")
        }, "Bingo"),
        CAPTURE_THE_FLAG("CaptureTheFlag", NamedTextColor.BLUE, 3, 7, Spawn.CAPTURE_THE_FLAG, Material.BLUE_BANNER, new Component[]{
                line("Arbeite mit deinem Team zusammen,"),
                line("um die ", Messages.hl("Flagge"), " des ", Messages.hl("gegnerischen Teams")),
                line("zu erobern und zu sichern!"),
                Component.empty(), LEGACY_NOTE
        }, "CTF"),
        FORCE_ITEM_BATTLE("ForceItemBattle", TextColor.color(0xF9A03F), 3, 5, Spawn.FORCE_ITEM_BATTLE, Material.ITEM_FRAME, new Component[]{
                line("Finde mit deinem Team so viele"),
                line("der ", Messages.hl("zufällig vorgegebenen Items"), " wie möglich."),
                line("Wer am Ende die ", Messages.hl("meisten Items"), " hat, gewinnt!")
        }, "ForceItemBattle"),
        KEKSTURM("Keksturm", TextColor.color(0xC68642), 4, 3, Spawn.KEKSTURM, Material.BRICKS, new Component[]{
                line("Sammle mit deinem Team ", Messages.hl("Cookies"), ","),
                line("baue ", Messages.hl("Maschinen"), " und lass euren"),
                line(Messages.hl("Turm"), " als Erstes fertig bauen")
        }, "Keksturm");

        private final String displayName;
        private final TextColor color;
        private final int row;
        private final int column;
        private final Spawn spawn;
        private final Material icon;
        private final Component[] description;
        private final String[] tasks;

        Navigation(String displayName, TextColor color, int row, int column, Spawn spawn, Material icon,
                   Component[] description, String... tasks) {
            this.displayName = displayName;
            this.color = color;
            this.row = row;
            this.column = column;
            this.spawn = spawn;
            this.icon = icon;
            this.description = description;
            this.tasks = tasks;
        }
    }
}
