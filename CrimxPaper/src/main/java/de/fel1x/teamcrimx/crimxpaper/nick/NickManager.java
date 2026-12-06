package de.fel1x.teamcrimx.crimxpaper.nick;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.nick.NickSkin;
import de.fel1x.teamcrimx.crimxapi.party.Party;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Nicks on game servers: a player with {@value #PERMISSION} and auto nick switched on (lobby hotbar)
 * logs in with a generated name and a skin of the pool. The profile is replaced before the login,
 * so name, skin, tab list and join message all show the nick.
 * <p>
 * Everybody sees the default rank. Party members and players with {@value #SEE_PERMISSION} also see
 * the real rank and name ({@link #canSeeReal}) in chat and in the team tab list.
 * Code that stores names (stats) must use {@link #getRealName(Player)}.
 */
public final class NickManager implements Listener {

    public static final String PERMISSION = "crimxapi.nick";
    public static final String SEE_PERMISSION = "crimxapi.nick.see";
    public static final String ADMIN_PERMISSION = "crimxapi.nick.admin";

    private static final int NAME_ATTEMPTS = 15;
    private static final int ACTION_BAR_SECONDS = 6;

    private final CrimxPaper plugin;
    private final boolean enabled;
    private final NickNames names;
    private final Map<UUID, Nick> nicks = new ConcurrentHashMap<>();

    /**
     * @param enabled {@code false} in lobbies and on setup servers: nobody is nicked there
     */
    public NickManager(CrimxPaper plugin, boolean enabled) {
        this.plugin = plugin;
        this.enabled = enabled;
        this.names = new NickNames(plugin.getConfig().getConfigurationSection("nick"));
    }

    // ---------------------------------------------------------------- login

    // after LuckPerms has loaded the user (LOW), so the permission can be checked
    @EventHandler(priority = EventPriority.HIGH)
    public void on(AsyncPlayerPreLoginEvent event) {
        if (!this.enabled || event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return;
        }
        UUID uniqueId = event.getUniqueId();
        CrimxAPI api = CrimxAPI.get();
        try {
            if (!api.nicks().isAutoNick(uniqueId) || !this.plugin.getRankService().hasPermission(uniqueId, PERMISSION)) {
                return;
            }
            String nickName = this.claimName(uniqueId, api);
            if (nickName == null) {
                this.plugin.getLogger().warning("No free nickname found for " + event.getName());
                return;
            }
            PlayerProfile original = event.getPlayerProfile();
            ProfileProperty realTextures = original.getProperties().stream()
                    .filter(property -> property.getName().equals("textures")).findFirst().orElse(null);

            PlayerProfile profile = Bukkit.createProfileExact(uniqueId, nickName);
            original.getProperties().stream().filter(property -> !property.getName().equals("textures")).forEach(profile::setProperty);
            // without a skin in the pool the default skin is used - the own skin would give the player away
            NickSkin skin = api.nicks().randomSkin();
            if (skin != null) {
                profile.setProperty(new ProfileProperty("textures", skin.texture(), skin.signature()));
            }

            Party party = api.parties().getParty(uniqueId);
            Set<UUID> members = party != null ? Set.copyOf(party.members()) : Set.of();
            this.nicks.put(uniqueId, new Nick(uniqueId, event.getName(), nickName, realTextures, members));
            event.setPlayerProfile(profile);
        } catch (RuntimeException exception) {
            this.plugin.getLogger().log(Level.WARNING, "Could not nick " + event.getName(), exception);
            this.nicks.remove(uniqueId);
        }
    }

    private @Nullable String claimName(UUID uniqueId, CrimxAPI api) {
        String server = api.network().getCurrentServerName();
        for (int attempt = 0; attempt < NAME_ATTEMPTS; attempt++) {
            String name = this.names.next();
            if (!api.nicks().isKnownPlayer(name) && api.nicks().claimName(name, uniqueId, server)) {
                return name;
            }
        }
        return null;
    }

    // after the join messages of the game
    @EventHandler(priority = EventPriority.MONITOR)
    public void on(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Nick nick = this.nicks.get(player.getUniqueId());
        if (nick == null) {
            return;
        }
        Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            player.sendMessage(Messages.info(Prefix.NICK, "Dein Nickname ", Messages.hl(nick.nickName())));
            this.showActionBar(player, nick);
        });
    }

    private void showActionBar(Player player, Nick nick) {
        Component text = Messages.join(NamedTextColor.GRAY, "Dein Nickname", Prefix.SEPARATOR, Messages.text(nick.nickName(), NamedTextColor.DARK_PURPLE));
        int[] seconds = {0};
        BukkitTask[] task = new BukkitTask[1];
        task[0] = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
            if (!player.isOnline() || seconds[0]++ >= ACTION_BAR_SECONDS) {
                task[0].cancel();
                return;
            }
            player.sendActionBar(text);
        }, 0L, 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void on(PlayerQuitEvent event) {
        UUID uniqueId = event.getPlayer().getUniqueId();
        if (this.nicks.remove(uniqueId) != null) {
            CrimxAPI.get().async(() -> CrimxAPI.get().nicks().release(uniqueId));
        }
    }

    // ---------------------------------------------------------------- queries

    public boolean isNicked(Player player) {
        return this.nicks.containsKey(player.getUniqueId());
    }

    public @Nullable Nick get(UUID uniqueId) {
        return this.nicks.get(uniqueId);
    }

    public Collection<Nick> getAll() {
        return this.nicks.values();
    }

    /** @return the real name of a player, the name itself if they are not nicked */
    public String getRealName(Player player) {
        Nick nick = this.nicks.get(player.getUniqueId());
        return nick != null ? nick.realName() : player.getName();
    }

    /** @return {@code true} if the viewer may see the real rank and name of the target */
    public boolean canSeeReal(Player viewer, Player target) {
        Nick nick = this.nicks.get(target.getUniqueId());
        return nick == null || viewer.equals(target) || nick.party().contains(viewer.getUniqueId())
                || viewer.hasPermission(SEE_PERMISSION);
    }

    /**
     * @param shown the name as everybody sees it
     * @return real rank prefix, the shown name and the real name behind it, e.g. {@code [Admin] Nick (Name)}
     */
    public Component reveal(Player target, Component shown) {
        Nick nick = this.nicks.get(target.getUniqueId());
        if (nick == null) {
            return shown;
        }
        return Component.text()
                .append(this.plugin.getRankService().getRankPrefix(target.getUniqueId()))
                .append(shown)
                .append(Component.text(" (" + nick.realName() + ")", NamedTextColor.GRAY))
                .build();
    }
}
