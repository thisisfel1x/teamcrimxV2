package de.fel1x.teamcrimx.crimxlobby.player;

import com.mongodb.client.model.Updates;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.clan.Clan;
import de.fel1x.teamcrimx.crimxapi.database.MongoDBCollection;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxapi.user.NetworkUser;
import de.fel1x.teamcrimx.crimxlobby.CrimxLobby;
import de.fel1x.teamcrimx.crimxlobby.player.LobbyPlayer.HiderState;
import de.fel1x.teamcrimx.crimxlobby.spawn.Spawn;
import de.fel1x.teamcrimx.crimxpaper.nick.NickManager;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bson.Document;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Owns the {@link LobbyPlayer} of every online player and everything which depends on that
 * state: hotbar, player hider, build mode and the join / quit data flow. Main thread only.
 */
public final class LobbyPlayerManager {

    public static final String VIP_PERMISSION = "crimxlobby.vip";

    public static final int SLOT_NAVIGATOR = 0;
    public static final int SLOT_HIDER = 1;
    public static final int SLOT_DUEL = 3;
    public static final int SLOT_NICK = 4;
    public static final int SLOT_COSMETICS = 5;
    /** only while the player waits in the queue */
    public static final int SLOT_QUEUE = 6;
    public static final int SLOT_SWITCHER = 7;
    public static final int SLOT_PROFILE = 8;

    private static final ItemStack NAVIGATOR = new ItemBuilder(Material.MUSIC_DISC_CAT)
            .setName(Messages.itemName("Teleporter", NamedTextColor.GREEN)).toItemStack();
    private static final ItemStack DUEL = new ItemBuilder(Material.SHEARS)
            .setName(Messages.itemName("Duell", TextColor.color(0xEBCC34))).toItemStack();
    private static final ItemStack COSMETICS = new ItemBuilder(Material.CHEST_MINECART)
            .setName(Messages.itemName("Dein Inventar", NamedTextColor.YELLOW)).toItemStack();
    private static final ItemStack SWITCHER = new ItemBuilder(Material.MOJANG_BANNER_PATTERN)
            .setName(Messages.itemName("Lobby wechseln", NamedTextColor.YELLOW)).toItemStack();

    private final CrimxLobby plugin;
    private final CrimxAPI api = CrimxAPI.get();
    private final Map<UUID, LobbyPlayer> players = new HashMap<>();

    public LobbyPlayerManager(CrimxLobby plugin) {
        this.plugin = plugin;
    }

    public LobbyPlayer get(Player player) {
        return this.players.computeIfAbsent(player.getUniqueId(), LobbyPlayer::new);
    }

    public boolean isBuilding(Player player) {
        LobbyPlayer lobbyPlayer = this.players.get(player.getUniqueId());
        return lobbyPlayer != null && lobbyPlayer.isBuilding();
    }

    // ---------------------------------------------------------------- join / quit

    /**
     * Prepares the player with default values right away and applies the stored values as soon
     * as they arrive from the database.
     */
    public void handleJoin(Player player) {
        LobbyPlayer lobbyPlayer = this.get(player);
        UUID uniqueId = player.getUniqueId();

        this.resetPlayer(player);
        this.giveHotbar(player);
        this.teleport(player, Spawn.SPAWN);
        this.plugin.getLobbyScoreboard().show(player, lobbyPlayer);
        this.applyHiderStatesOnJoin(player);

        Tasks.async(() -> this.load(uniqueId, player.getName()), data -> {
            if (player.isOnline() && this.players.get(uniqueId) == lobbyPlayer) {
                this.applyLoadedData(player, lobbyPlayer, data);
            }
        });
    }

    public void handleQuit(Player player) {
        LobbyPlayer lobbyPlayer = this.players.remove(player.getUniqueId());
        this.plugin.getLobbyScoreboard().hide(player);
        if (lobbyPlayer == null || !lobbyPlayer.isLoaded()) {
            return; // never overwrite stored values with defaults
        }

        UUID uniqueId = player.getUniqueId();
        Document values = new Document("lastLocation", serialize(player.getLocation()))
                .append("defaultSpawn", lobbyPlayer.isSpawnAtLastLocation())
                .append("playerhiderState", lobbyPlayer.getHiderState().ordinal());
        Tasks.async(() -> this.api.getMongoDB().set(uniqueId, MongoDBCollection.LOBBY, values));
    }

    // blocking - runs off the main thread
    private LoadedData load(UUID uniqueId, String name) {
        this.api.getMongoDB().upsert(uniqueId, MongoDBCollection.LOBBY, Updates.combine(
                Updates.set("name", name),
                Updates.setOnInsert("lastLocation", ""),
                Updates.setOnInsert("lastReward", 0L),
                Updates.setOnInsert("playerhiderState", 0),
                Updates.setOnInsert("defaultSpawn", true),
                Updates.setOnInsert("hotbarSound", true)));

        Document lobby = this.api.getMongoDB().getDocument(uniqueId, MongoDBCollection.LOBBY);
        NetworkUser user = this.api.users().find(uniqueId);
        Clan clan = this.api.clans().getClanOf(uniqueId);
        List<UUID> friends = this.api.friends().getFriendIds(uniqueId);
        int onlineFriends = (int) friends.stream().filter(this.api.network()::isOnline).count();

        return new LoadedData(
                lobby != null && lobby.get("playerhiderState") instanceof Number state ? state.intValue() : 0,
                lobby == null || lobby.getBoolean("defaultSpawn", true),
                lobby != null ? lobby.getString("lastLocation") : null,
                this.api.nicks().isAutoNick(uniqueId),
                user != null ? user.coins() : 0,
                user != null ? user.onlineTime() : 0L,
                clan != null ? clan.members().size() + " Mitglieder [" + clan.tag() + "]" : null,
                friends, onlineFriends);
    }

    private void applyLoadedData(Player player, LobbyPlayer lobbyPlayer, LoadedData data) {
        lobbyPlayer.setHiderState(HiderState.byId(data.hiderState()));
        lobbyPlayer.setSpawnAtLastLocation(data.spawnAtLastLocation());
        lobbyPlayer.setNick(data.nick());
        lobbyPlayer.setCoins(data.coins());
        lobbyPlayer.setOnlineTime(data.onlineTime());
        lobbyPlayer.setClanLine(data.clanLine());
        lobbyPlayer.getFriends().addAll(data.friends());
        lobbyPlayer.setOnlineFriends(data.onlineFriends());
        lobbyPlayer.setLoaded(true);

        if (data.spawnAtLastLocation()) {
            Location lastLocation = deserialize(data.lastLocation());
            if (lastLocation != null) {
                player.teleport(lastLocation);
            }
        }

        if (!lobbyPlayer.isBuilding()) {
            this.giveHotbar(player);
        }
        this.applyHiderState(player, lobbyPlayer.getHiderState());
        this.plugin.getLobbyScoreboard().update(player, lobbyPlayer);
    }

    // ---------------------------------------------------------------- inventory

    public void resetPlayer(Player player) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.getActivePotionEffects().forEach(effect -> player.removePotionEffect(effect.getType()));
        player.setFoodLevel(20);
        player.setHealth(player.getAttribute(Attribute.MAX_HEALTH).getValue());
        player.setGameMode(GameMode.ADVENTURE);
    }

    public void giveHotbar(Player player) {
        LobbyPlayer lobbyPlayer = this.get(player);

        player.getInventory().setItem(SLOT_NAVIGATOR, NAVIGATOR);
        player.getInventory().setItem(SLOT_HIDER, hiderItem(lobbyPlayer.getHiderState()));
        player.getInventory().setItem(SLOT_DUEL, DUEL);
        player.getInventory().setItem(SLOT_COSMETICS, COSMETICS);
        player.getInventory().setItem(SLOT_SWITCHER, SWITCHER);
        player.getInventory().setItem(SLOT_PROFILE, new ItemBuilder(Material.PLAYER_HEAD)
                .setName(Messages.itemName("Profil", NamedTextColor.GOLD))
                .setSkullProfile(player.getPlayerProfile()).toItemStack());

        if (player.hasPermission(NickManager.PERMISSION)) {
            player.getInventory().setItem(SLOT_NICK, nickItem(lobbyPlayer.isNick()));
        }
        this.plugin.getQuickJoin().giveItem(player);
    }

    private static ItemStack hiderItem(HiderState state) {
        return switch (state) {
            case ALL -> new ItemBuilder(Material.LIME_DYE).setName(Component.text().append(Prefix.BULLET)
                    .append(Messages.join(NamedTextColor.GRAY, "Du siehst ", Messages.text("alle Spieler", NamedTextColor.GREEN)))
                    .build()).toItemStack();
            case VIP_ONLY -> new ItemBuilder(Material.PURPLE_DYE).setName(Component.text().append(Prefix.BULLET)
                    .append(Messages.join(NamedTextColor.GRAY, "Du siehst ", Messages.text("nur VIPs", NamedTextColor.DARK_PURPLE)))
                    .build()).toItemStack();
            case NOBODY -> new ItemBuilder(Material.RED_DYE).setName(Component.text().append(Prefix.BULLET)
                    .append(Messages.join(NamedTextColor.GRAY, "Du siehst ", Messages.text("keine Spieler", NamedTextColor.RED)))
                    .build()).toItemStack();
        };
    }

    private static ItemStack nickItem(boolean enabled) {
        return new ItemBuilder(Material.NAME_TAG).setName(Component.text().append(Prefix.BULLET)
                .append(Messages.join(NamedTextColor.DARK_PURPLE, "Auto-Nick ", Messages.text("» ", NamedTextColor.GRAY),
                        Messages.text(enabled ? "aktiviert" : "deaktiviert", enabled ? NamedTextColor.GREEN : NamedTextColor.RED)))
                .build()).toItemStack();
    }

    // ---------------------------------------------------------------- nick

    public void toggleNick(Player player) {
        LobbyPlayer lobbyPlayer = this.get(player);
        if (!player.hasPermission(NickManager.PERMISSION) || !lobbyPlayer.isLoaded()) {
            return;
        }

        boolean enabled = !lobbyPlayer.isNick();
        lobbyPlayer.setNick(enabled);
        player.getInventory().setItem(SLOT_NICK, nickItem(enabled));
        player.sendMessage(enabled
                ? Messages.success(Prefix.NICK, "Du wirst in Spielen ab jetzt automatisch genickt")
                : Messages.info(Prefix.NICK, "Du wirst in Spielen nicht mehr genickt"));

        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> this.api.nicks().setAutoNick(uniqueId, enabled));
    }

    // ---------------------------------------------------------------- player hider

    public void cycleHiderState(Player player) {
        LobbyPlayer lobbyPlayer = this.get(player);
        lobbyPlayer.setHiderState(lobbyPlayer.getHiderState().next());
        this.applyHiderState(player, lobbyPlayer.getHiderState());
        player.getInventory().setItem(SLOT_HIDER, hiderItem(lobbyPlayer.getHiderState()));
    }

    private void applyHiderState(Player player, HiderState state) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(player)) {
                this.setVisible(player, other, state);
            }
        }
    }

    // the joining player has to respect the hider state of everybody who is already online
    private void applyHiderStatesOnJoin(Player joined) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            LobbyPlayer lobbyPlayer = this.players.get(other.getUniqueId());
            if (!other.equals(joined) && lobbyPlayer != null) {
                this.setVisible(other, joined, lobbyPlayer.getHiderState());
            }
        }
    }

    private void setVisible(Player viewer, Player target, HiderState state) {
        boolean visible = state == HiderState.ALL
                || (state == HiderState.VIP_ONLY && target.hasPermission(VIP_PERMISSION));
        if (visible) {
            viewer.showPlayer(this.plugin, target);
        } else {
            viewer.hidePlayer(this.plugin, target);
        }
    }

    // ---------------------------------------------------------------- build mode

    public void toggleBuild(Player player) {
        LobbyPlayer lobbyPlayer = this.get(player);
        lobbyPlayer.setBuilding(!lobbyPlayer.isBuilding());
        this.resetPlayer(player);

        if (lobbyPlayer.isBuilding()) {
            this.plugin.getCosmetics().stopActive(player);
            player.setGameMode(GameMode.CREATIVE);
            player.sendMessage(Messages.info(Prefix.LOBBY, "Du bist nun im ", Messages.hl("Baumodus")));
        } else {
            this.giveHotbar(player);
            this.plugin.getCosmetics().startSelected(player);
            player.sendMessage(Messages.info(Prefix.LOBBY, "Du bist nun nicht mehr im ", Messages.hl("Baumodus")));
        }
    }

    // ---------------------------------------------------------------- teleport

    public void teleport(Player player, Spawn spawn) {
        Location location = this.plugin.getSpawnManager().get(spawn);
        if (location == null) {
            player.sendMessage(Messages.error(Prefix.LOBBY, "Diese Position wurde noch nicht gesetzt"));
            return;
        }
        player.teleport(location);
    }

    // format: world:x:y:z:pitch:yaw
    private static String serialize(Location location) {
        return location.getWorld().getName() + ":" + location.getX() + ":" + location.getY() + ":" + location.getZ()
                + ":" + location.getPitch() + ":" + location.getYaw();
    }

    private static @Nullable Location deserialize(@Nullable String serialized) {
        if (serialized == null) {
            return null;
        }
        String[] split = serialized.split(":");
        if (split.length != 6) {
            return null;
        }
        World world = Bukkit.getWorld(split[0]);
        if (world == null) {
            return null;
        }
        try {
            return new Location(world, Double.parseDouble(split[1]), Double.parseDouble(split[2]),
                    Double.parseDouble(split[3]), Float.parseFloat(split[5]), Float.parseFloat(split[4]));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private record LoadedData(int hiderState, boolean spawnAtLastLocation, @Nullable String lastLocation, boolean nick,
                              int coins, long onlineTime, @Nullable String clanLine, List<UUID> friends,
                              int onlineFriends) {
    }
}
