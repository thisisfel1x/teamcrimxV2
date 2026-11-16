package de.fel1x.teamcrimx.crimxlobby.inventory;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.friends.FriendInfo;
import de.fel1x.teamcrimx.crimxapi.friends.FriendResult;
import de.fel1x.teamcrimx.crimxapi.friends.FriendSetting;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.player.LobbyPlayer;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import dev.triumphteam.gui.guis.BaseGui;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.GuiItem;
import dev.triumphteam.gui.guis.PaginatedGui;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Profile of a player: friend list, friend options and settings.
 * <p>
 * The data is loaded off the main thread before an inventory opens; the inventory itself is
 * built once and then only changed in place.
 */
public final class ProfileInventory {

    private static final ItemStack PARTY = new ItemBuilder(Material.CAKE)
            .setName(Messages.itemName("Party", NamedTextColor.DARK_PURPLE))
            .setLore(Component.empty(), Messages.item("Lade Freunde über ihr Profil oder", NamedTextColor.GRAY),
                    Messages.item("mit /party invite <Name> ein", NamedTextColor.GRAY)).toItemStack();
    private static final ItemStack CLAN = new ItemBuilder(Material.DIAMOND_CHESTPLATE)
            .setName(Messages.itemName("Clan", NamedTextColor.AQUA))
            .setLore(Component.empty(), Messages.item("Verwalte deinen Clan mit /clan", NamedTextColor.GRAY)).toItemStack();
    private static final ItemStack SETTINGS = new ItemBuilder(Material.REPEATER)
            .setName(Messages.itemName("Einstellungen", NamedTextColor.RED)).toItemStack();

    private final CrimxLobby plugin;
    private final CrimxAPI api = CrimxAPI.get();

    public ProfileInventory(CrimxLobby plugin) {
        this.plugin = plugin;
    }

    // ---------------------------------------------------------------- friends

    public void openFriends(Player player) {
        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> this.api.friends().getFriends(uniqueId), friends -> {
            if (!player.isOnline()) {
                return;
            }

            // the list is fresh - use it to correct the scoreboard as well
            LobbyPlayer lobbyPlayer = this.plugin.getPlayers().get(player);
            lobbyPlayer.getFriends().clear();
            friends.forEach(friend -> lobbyPlayer.getFriends().add(friend.uniqueId()));
            lobbyPlayer.setOnlineFriends((int) friends.stream().filter(FriendInfo::online).count());
            this.plugin.getLobbyScoreboard().updateFriends(player, lobbyPlayer.getOnlineFriends(), friends.size());

            PaginatedGui gui = Gui.paginated().title(Component.text("● Profil")).rows(6)
                    .pageSize(Guis.CONTENT_SIZE).disableAllInteractions().create();
            Guis.frame(gui);
            Guis.pageArrows(gui);
            this.setNavigation(gui, player);

            for (FriendInfo friend : friends) {
                gui.addItem(new GuiItem(friendItem(friend, true), event -> this.openFriendOptions(player, friend)));
            }
            gui.open(player);
        });
    }

    private void openFriendOptions(Player player, FriendInfo friend) {
        Gui gui = Gui.gui().title(Component.text("● Freunde - " + friend.name())).rows(3).disableAllInteractions().create();
        gui.getFiller().fillTop(Guis.filler());
        gui.getFiller().fillBottom(Guis.filler());

        UUID uniqueId = player.getUniqueId();
        gui.setItem(2, 2, new GuiItem(friendItem(friend, false)));

        if (friend.online()) {
            gui.setItem(2, 4, new GuiItem(new ItemBuilder(Material.CAKE).setName(Component.text().append(Prefix.BULLET)
                    .append(Messages.join(NamedTextColor.GRAY, "Zur ", Messages.text("Party", NamedTextColor.DARK_PURPLE), " einladen"))
                    .build()).toItemStack(), event -> {
                player.closeInventory();
                Tasks.async(() -> switch (this.api.parties().invite(uniqueId, friend.uniqueId())) {
                    case SUCCESS -> null;
                    case NOT_LEADER -> "Nur der Partyleiter kann Spieler einladen";
                    case TARGET_IN_PARTY -> "Dieser Spieler ist bereits in einer Party";
                    case ALREADY_INVITED -> "Dieser Spieler wurde bereits eingeladen";
                    case NOT_ALLOWED -> "Dieser Spieler nimmt keine Partyeinladungen an";
                    case PARTY_FULL -> "Die Party ist voll";
                    default -> "Dieser Spieler kann gerade nicht eingeladen werden";
                }, error -> {
                    if (error != null) {
                        player.sendMessage(Messages.error(Prefix.PARTY, error));
                    }
                });
            }));

            gui.setItem(2, 6, new GuiItem(new ItemBuilder(Material.ENDER_PEARL).setName(Component.text().append(Prefix.BULLET)
                    .append(Messages.join(NamedTextColor.GRAY, "Freund ", Messages.hl("nachspringen"))).build())
                    .toItemStack(), event -> {
                player.closeInventory();
                boolean force = player.hasPermission("crimxapi.friend.forcejump");
                Tasks.async(() -> this.api.friends().jumpTo(uniqueId, friend.uniqueId(), force), result -> {
                    if (result == FriendResult.SAME_SERVER) {
                        Player target = player.getServer().getPlayer(friend.uniqueId());
                        if (target != null) {
                            player.teleport(target);
                        }
                    } else if (result == FriendResult.NOT_ALLOWED) {
                        player.sendMessage(Messages.error(Prefix.FRIENDS, "Du kannst diesem Spieler nicht nachspringen"));
                    } else if (!result.isSuccess()) {
                        player.sendMessage(Messages.error(Prefix.FRIENDS, "Dieser Spieler ist nicht mehr online"));
                    }
                });
            }));
        }

        gui.setItem(2, 5, new GuiItem(new ItemBuilder(Material.IRON_CHESTPLATE).setName(Component.text().append(Prefix.BULLET)
                .append(Messages.join(NamedTextColor.GRAY, "In ", Messages.text("Clan", NamedTextColor.AQUA), " einladen")).build())
                .toItemStack(), event -> {
            player.closeInventory();
            Tasks.async(() -> switch (this.api.clans().invite(uniqueId, friend.uniqueId())) {
                case SUCCESS -> Messages.info(Prefix.CLAN, Messages.hl(friend.name()), " wurde in den Clan eingeladen");
                case NOT_IN_CLAN -> Messages.error(Prefix.CLAN, "Du bist in keinem Clan");
                case NOT_OWNER -> Messages.error(Prefix.CLAN, "Nur der Clanbesitzer kann Spieler einladen");
                case TARGET_IN_CLAN -> Messages.error(Prefix.CLAN, "Dieser Spieler ist bereits in einem Clan");
                case ALREADY_INVITED -> Messages.error(Prefix.CLAN, "Dieser Spieler wurde bereits eingeladen");
                default -> Messages.error(Prefix.CLAN, "Dieser Spieler nimmt keine Claneinladungen an");
            }, player::sendMessage);
        }));

        gui.setItem(2, 8, new GuiItem(new ItemBuilder(Material.BARRIER)
                .setName(Messages.itemName("Freund entfernen", NamedTextColor.RED)).toItemStack(), event -> {
            player.closeInventory();
            Tasks.async(() -> this.api.friends().removeFriend(uniqueId, friend.uniqueId()));
        }));

        gui.open(player);
    }

    private static ItemStack friendItem(FriendInfo friend, boolean clickHint) {
        ItemBuilder item = new ItemBuilder(friend.online() ? Material.PLAYER_HEAD : Material.SKELETON_SKULL)
                .setName(Component.text().append(Messages.hl(friend.name())).append(Prefix.SEPARATOR)
                        .append(Component.text(friend.online() ? "online" : "offline",
                                friend.online() ? NamedTextColor.GREEN : NamedTextColor.RED)).build());
        if (friend.online()) {
            item.setSkullOwner(friend.uniqueId(), friend.name());
            item.addLoreLine(Messages.join(NamedTextColor.GRAY, "Verbundener Server", Prefix.SEPARATOR,
                    Messages.text(friend.serverName(), NamedTextColor.GREEN)));
        }
        if (clickHint) {
            item.addLoreLine(Component.empty());
            item.addLoreLine(Messages.join(NamedTextColor.GRAY, Messages.hl("Klicke"), " für weitere Optionen"));
        }
        return item.toItemStack();
    }

    // ---------------------------------------------------------------- settings

    public void openSettings(Player player) {
        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> this.api.friends().getSettings(uniqueId), settings -> {
            if (!player.isOnline()) {
                return;
            }

            Gui gui = Gui.gui().title(Component.text("● Einstellungen")).rows(6).disableAllInteractions().create();
            Guis.frame(gui);
            this.setNavigation(gui, player);

            int column = 2;
            for (FriendSetting setting : FriendSetting.values()) {
                this.setFriendSetting(gui, column++, player, settings, setting);
            }
            this.setSpawnSetting(gui, player);
            gui.open(player);
        });
    }

    private void setFriendSetting(Gui gui, int column, Player player, Map<FriendSetting, Boolean> settings, FriendSetting setting) {
        boolean enabled = settings.get(setting);
        ItemStack item = new ItemBuilder(icon(setting))
                .setName(Guis.toggleName(setting.getDisplayName(), enabled))
                .setLore(Component.empty(), Messages.item(setting.getDescription(), NamedTextColor.GRAY), Component.empty())
                .addGlow(enabled).toItemStack();

        gui.updateItem(4, column, new GuiItem(item, event -> {
            settings.put(setting, !enabled);
            this.setFriendSetting(gui, column, player, settings, setting);

            UUID uniqueId = player.getUniqueId();
            Tasks.async(() -> this.api.friends().setSetting(uniqueId, setting, !enabled));
        }));
    }

    private void setSpawnSetting(Gui gui, Player player) {
        LobbyPlayer lobbyPlayer = this.plugin.getPlayers().get(player);
        boolean enabled = lobbyPlayer.isSpawnAtLastLocation();
        ItemStack item = new ItemBuilder(Material.MAGMA_CREAM)
                .setName(Guis.toggleName("Spawnpoint", enabled))
                .setLore(Component.empty(),
                        Messages.join(NamedTextColor.GRAY, Messages.text("Aktiviert", NamedTextColor.GREEN), Prefix.SEPARATOR,
                                "Du spawnst an deiner letzten Position"),
                        Messages.join(NamedTextColor.GRAY, Messages.text("Deaktiviert", NamedTextColor.RED), Prefix.SEPARATOR,
                                "Du spawnst immer am Spawn"),
                        Component.empty())
                .addGlow(enabled).toItemStack();

        // saved together with the rest of the lobby data when the player leaves
        gui.updateItem(4, 7, new GuiItem(item, event -> {
            lobbyPlayer.setSpawnAtLastLocation(!enabled);
            this.setSpawnSetting(gui, player);
        }));
    }

    private static Material icon(FriendSetting setting) {
        return switch (setting) {
            case CAN_JUMP_TO_FRIEND -> Material.NETHERITE_BOOTS;
            case CAN_INVITE_TO_PARTY -> Material.SWEET_BERRIES;
            case CAN_INVITE_TO_CLAN -> Material.SHIELD;
            case CAN_WRITE_PRIVATE -> Material.ENDER_EYE;
        };
    }

    // ---------------------------------------------------------------- shared header

    private void setNavigation(BaseGui gui, Player player) {
        gui.setItem(1, 3, new GuiItem(new ItemBuilder(Material.PLAYER_HEAD)
                .setName(Messages.itemName("Freunde", NamedTextColor.GREEN))
                .setSkullProfile(player.getPlayerProfile()).toItemStack(), event -> this.openFriends(player)));
        gui.setItem(1, 4, new GuiItem(PARTY));
        gui.setItem(1, 6, new GuiItem(CLAN));
        gui.setItem(1, 7, new GuiItem(SETTINGS, event -> this.openSettings(player)));
    }
}
