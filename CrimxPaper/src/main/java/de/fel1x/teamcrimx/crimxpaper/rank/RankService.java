package de.fel1x.teamcrimx.crimxpaper.rank;

import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.cacheddata.CachedMetaData;
import net.luckperms.api.event.EventSubscription;
import net.luckperms.api.event.user.UserDataRecalculateEvent;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.megavex.scoreboardlibrary.api.team.ScoreboardTeam;
import net.megavex.scoreboardlibrary.api.team.TeamDisplay;
import net.megavex.scoreboardlibrary.api.team.TeamManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ranks of the network, read from LuckPerms: the prefix of a player's primary group becomes
 * their display name, tab list name and name tag; the group weight sorts the tab list.
 * <p>
 * LuckPerms stores prefixes as plain strings. Both MiniMessage ({@code <red>[Admin] }) and legacy
 * codes ({@code &c[Admin] }) are understood - this is the only place where they are parsed.
 * Without LuckPerms on the server everybody is shown with a gray name.
 */
public final class RankService {

    /** What LuckPerms knows about the rank of a player */
    private record Rank(String group, int weight, Component prefix, TextColor nameColor) {
    }

    private static final Rank DEFAULT_RANK = new Rank("default", 0, Component.empty(), NamedTextColor.GRAY);
    private static final String COLOR_PROBE = "x";

    private final CrimxPaper plugin;
    private final @Nullable LuckPerms luckPerms;
    private final Map<UUID, Rank> ranks = new HashMap<>();

    private @Nullable EventSubscription<UserDataRecalculateEvent> subscription;
    private @Nullable TeamManager teamManager;
    private boolean nameTagsEnabled = true;

    public RankService(CrimxPaper plugin) {
        this.plugin = plugin;

        RegisteredServiceProvider<LuckPerms> provider = Bukkit.getPluginManager().isPluginEnabled("LuckPerms")
                ? Bukkit.getServicesManager().getRegistration(LuckPerms.class) : null;
        this.luckPerms = provider != null ? provider.getProvider() : null;

        if (this.luckPerms == null) {
            plugin.getLogger().warning("LuckPerms not found - ranks and prefixes are disabled");
            return;
        }
        // a rank change (group added, prefix edited) is applied to online players right away
        this.subscription = this.luckPerms.getEventBus().subscribe(plugin, UserDataRecalculateEvent.class, event -> {
            UUID uniqueId = event.getUser().getUniqueId();
            Tasks.sync(() -> {
                Player player = Bukkit.getPlayer(uniqueId);
                if (player != null) {
                    this.apply(player);
                }
            });
        });
    }

    public void close() {
        if (this.subscription != null) {
            this.subscription.close();
        }
        this.closeTeams();
    }

    // ---------------------------------------------------------------- online players

    /**
     * Sets display name, tab list name and name tag of a player according to their rank.
     */
    public void apply(Player player) {
        Rank rank = this.luckPerms != null ? this.readRank(this.luckPerms.getPlayerAdapter(Player.class).getUser(player)) : DEFAULT_RANK;
        this.ranks.put(player.getUniqueId(), rank);

        // nicked players show the default rank, the real one only to those who may see it
        boolean nicked = this.plugin.getNickManager().isNicked(player);
        Component displayName = displayName(nicked ? DEFAULT_RANK : rank, player.getName());
        player.displayName(displayName);
        if (this.nameTagsEnabled) {
            // without an own tab name the client formats the name with the team, which can differ per viewer
            player.playerListName(nicked ? null : displayName);
            if (nicked) {
                this.updateNickTag(player, rank);
            } else {
                this.updateNameTag(player, rank);
            }
            this.showRealRanksTo(player);
        }
    }

    public void remove(Player player) {
        this.ranks.remove(player.getUniqueId());
        if (this.teamManager != null) {
            this.teamManager.removePlayer(player);
            this.teamManager.teams().forEach(team -> team.defaultDisplay().removeEntry(player.getName()));
            this.teamManager.removeTeam(nickTeamName(player));
        }
    }

    /**
     * Game plugins show their own teams above the heads during a round and switch the rank name
     * tags off for that time. Enabling restores name tags and tab list names of everybody.
     */
    public void setNameTagsEnabled(boolean enabled) {
        this.nameTagsEnabled = enabled;
        if (!enabled) {
            this.closeTeams();
            return;
        }
        Bukkit.getOnlinePlayers().forEach(this::apply);
    }

    /** @return the real rank prefix of an online player, also if they are nicked */
    public Component getRankPrefix(UUID uniqueId) {
        Rank rank = this.ranks.get(uniqueId);
        return rank != null ? rank.prefix() : Component.empty();
    }

    /**
     * Checks a permission of a player who is logging in or offline. Loads the LuckPerms user if
     * necessary - never call on the main thread.
     */
    public boolean hasPermission(UUID uniqueId, String permission) {
        if (this.luckPerms == null) {
            return false;
        }
        User user = this.luckPerms.getUserManager().getUser(uniqueId);
        if (user == null) {
            user = this.luckPerms.getUserManager().loadUser(uniqueId).join();
        }
        return user.getCachedData().getPermissionData().checkPermission(permission).asBoolean();
    }

    // ---------------------------------------------------------------- any player

    /**
     * @return rank prefix + name of any player, also if they are offline or on another server.
     * Loads the LuckPerms user if necessary - do not call on the main thread for offline players
     */
    public Component getDisplayName(UUID uniqueId, String name) {
        Player online = Bukkit.getPlayer(uniqueId);
        if (online != null) {
            return online.displayName();
        }
        if (this.luckPerms == null) {
            return Component.text(name, DEFAULT_RANK.nameColor());
        }

        User user = this.luckPerms.getUserManager().getUser(uniqueId);
        if (user == null && !Bukkit.isPrimaryThread()) {
            user = this.luckPerms.getUserManager().loadUser(uniqueId).join();
        }
        return displayName(user != null ? this.readRank(user) : DEFAULT_RANK, name);
    }

    // ---------------------------------------------------------------- internals

    private Rank readRank(User user) {
        CachedMetaData meta = user.getCachedData().getMetaData();
        String groupName = meta.getPrimaryGroup() != null ? meta.getPrimaryGroup() : "default";
        Group group = this.luckPerms.getGroupManager().getGroup(groupName);
        int weight = group != null ? group.getWeight().orElse(0) : 0;

        String rawPrefix = meta.getPrefix() != null ? meta.getPrefix() : "";
        // the color the prefix ends with is the color of the name
        Component probe = parse(rawPrefix + COLOR_PROBE);
        TextColor nameColor = lastColor(probe);
        return new Rank(groupName, weight, parse(rawPrefix), nameColor != null ? nameColor : NamedTextColor.GRAY);
    }

    private static Component displayName(Rank rank, String name) {
        return Component.text().append(rank.prefix()).append(Component.text(name, rank.nameColor())).build();
    }

    private static Component parse(String text) {
        if (text.isEmpty()) {
            return Component.empty();
        }
        return text.indexOf('<') >= 0 ? MiniMessage.miniMessage().deserialize(text)
                : LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }

    // depth first: the color of the last piece of text
    private static @Nullable TextColor lastColor(Component component) {
        TextColor color = component.color();
        for (Component child : component.children()) {
            TextColor childColor = lastColor(child.colorIfAbsent(color));
            if (childColor != null) {
                color = childColor;
            }
        }
        return color;
    }

    private void updateNameTag(Player player, Rank rank) {
        TeamManager manager = this.teamManager();
        if (!manager.players().contains(player)) {
            manager.addPlayer(player);
        }

        // the client sorts the tab list by team name: high weights first
        String teamName = String.format("%04d%s", Math.clamp(9999 - rank.weight(), 0, 9999), rank.group());
        teamName = teamName.substring(0, Math.min(teamName.length(), 32));

        for (ScoreboardTeam team : manager.teams()) {
            team.defaultDisplay().removeEntry(player.getName());
        }
        TeamDisplay display = manager.createIfAbsent(teamName).defaultDisplay();
        display.prefix(rank.prefix());
        display.playerColor(NamedTextColor.nearestTo(rank.nameColor()));
        display.addEntry(player.getName());
    }

    /**
     * A nicked player gets an own team: by default it looks like the default rank, viewers who may
     * see the real rank get a second display of the same team with the real prefix.
     */
    private void updateNickTag(Player player, Rank realRank) {
        TeamManager manager = this.teamManager();
        if (!manager.players().contains(player)) {
            manager.addPlayer(player);
        }
        for (ScoreboardTeam team : manager.teams()) {
            team.defaultDisplay().removeEntry(player.getName());
        }
        ScoreboardTeam team = manager.createIfAbsent(nickTeamName(player));
        TeamDisplay display = team.defaultDisplay();
        display.prefix(DEFAULT_RANK.prefix());
        display.playerColor(NamedTextColor.nearestTo(DEFAULT_RANK.nameColor()));
        display.addEntry(player.getName());

        TeamDisplay real = team.createDisplay();
        real.prefix(realRank.prefix());
        real.playerColor(NamedTextColor.nearestTo(realRank.nameColor()));
        real.addEntry(player.getName());
        for (Player viewer : manager.players()) {
            if (this.plugin.getNickManager().canSeeReal(viewer, player)) {
                team.display(viewer, real);
            }
        }
    }

    // a viewer who joins later gets the real displays of all nicked players they may see
    private void showRealRanksTo(Player viewer) {
        TeamManager manager = this.teamManager();
        for (Player target : Bukkit.getOnlinePlayers()) {
            ScoreboardTeam team = manager.team(nickTeamName(target));
            Rank rank = this.ranks.get(target.getUniqueId());
            if (team == null || rank == null || target.equals(viewer) || !this.plugin.getNickManager().canSeeReal(viewer, target)) {
                continue;
            }
            TeamDisplay real = team.createDisplay();
            real.prefix(rank.prefix());
            real.playerColor(NamedTextColor.nearestTo(rank.nameColor()));
            real.addEntry(target.getName());
            team.display(viewer, real);
        }
    }

    // sorted behind all ranks, like the default rank
    private static String nickTeamName(Player player) {
        return "9999~" + player.getName();
    }

    private TeamManager teamManager() {
        if (this.teamManager == null) {
            this.teamManager = CrimxPaper.getInstance().getScoreboardLibrary().createTeamManager();
        }
        return this.teamManager;
    }

    private void closeTeams() {
        if (this.teamManager != null) {
            this.teamManager.close();
            this.teamManager = null;
        }
    }
}
