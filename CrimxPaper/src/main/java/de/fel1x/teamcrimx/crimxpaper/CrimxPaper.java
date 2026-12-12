package de.fel1x.teamcrimx.crimxpaper;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.CrimxConfig;
import de.fel1x.teamcrimx.crimxapi.server.ServerType;
import de.fel1x.teamcrimx.crimxpaper.command.NickListCommand;
import de.fel1x.teamcrimx.crimxpaper.command.NickSkinCommand;
import de.fel1x.teamcrimx.crimxpaper.game.IdleShutdown;
import de.fel1x.teamcrimx.crimxpaper.nick.NickManager;
import de.fel1x.teamcrimx.crimxpaper.game.SetupMode;
import de.fel1x.teamcrimx.crimxpaper.command.ClanCommand;
import de.fel1x.teamcrimx.crimxpaper.command.CoinsCommand;
import de.fel1x.teamcrimx.crimxpaper.command.CosmeticDebugCommand;
import de.fel1x.teamcrimx.crimxpaper.command.FriendCommand;
import de.fel1x.teamcrimx.crimxpaper.command.JoinMeCommand;
import de.fel1x.teamcrimx.crimxpaper.command.MatchCommand;
import de.fel1x.teamcrimx.crimxpaper.command.PartyCommand;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.CosmeticManager;
import de.fel1x.teamcrimx.crimxpaper.event.PlayerCoinsChangeEvent;
import de.fel1x.teamcrimx.crimxpaper.listener.NetworkEventListener;
import de.fel1x.teamcrimx.crimxpaper.listener.AdvancementListener;
import de.fel1x.teamcrimx.crimxpaper.listener.PlayerConnectionListener;
import de.fel1x.teamcrimx.crimxpaper.network.PaperNetworkBridge;
import de.fel1x.teamcrimx.crimxpaper.npc.NpcManager;
import de.fel1x.teamcrimx.crimxpaper.rank.RankService;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import net.megavex.scoreboardlibrary.api.ScoreboardLibrary;
import net.megavex.scoreboardlibrary.api.exception.NoPacketAdapterAvailableException;
import net.megavex.scoreboardlibrary.api.noop.NoopScoreboardLibrary;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Objects;
import java.util.logging.Level;

/**
 * The "CrimxAPI" plugin: boots the platform independent {@link CrimxAPI} and provides everything
 * Paper specific that all servers share (commands, cosmetics, NPCs, scoreboards, utilities).
 */
public final class CrimxPaper extends JavaPlugin {

    private static CrimxPaper instance;

    private CrimxAPI api;
    private CosmeticManager cosmeticManager;
    private ScoreboardLibrary scoreboardLibrary;
    private NpcManager npcManager;
    private RankService rankService;
    private NickManager nickManager;
    private NetworkEventListener networkListener;
    private PaperNetworkBridge network;
    private List<String> lobbyTasks = List.of();

    public static CrimxPaper getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        try {
            this.enable();
        } catch (RuntimeException | LinkageError exception) {
            // every other plugin of the network needs CrimxAPI: a server without it is useless and
            // must not look like a running one to the cloud
            this.getLogger().log(Level.SEVERE, "CrimxAPI could not be enabled - stopping the server", exception);
            Bukkit.getPluginManager().disablePlugin(this);
            Bukkit.shutdown();
        }
    }

    private void enable() {
        instance = this;
        this.saveDefaultConfig();
        this.lobbyTasks = this.getConfig().getStringList("lobby-tasks");

        try {
            this.network = PaperNetworkBridge.create(this.getLogger());
        } catch (IllegalStateException exception) {
            this.getLogger().severe(exception.getMessage() + " - start this server through CrimxCloud");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        PaperNetworkBridge network = this.network;
        ServerType serverType = this.isLobbyTask(network.getCurrentTaskName())
                ? ServerType.LOBBY_SERVER : ServerType.GAME_SERVER;

        this.api = CrimxAPI.init(new CrimxConfig(
                this.getConfig().getString("mongodb.uri", CrimxConfig.DEFAULT_URI),
                this.getConfig().getString("mongodb.database", CrimxConfig.DEFAULT_DATABASE)), network, serverType);
        this.getLogger().info("Server type: " + serverType);

        this.cosmeticManager = new CosmeticManager();
        this.cosmeticManager.setDisplayCosmetics(serverType == ServerType.LOBBY_SERVER);

        this.npcManager = new NpcManager(this);

        try {
            this.scoreboardLibrary = ScoreboardLibrary.loadScoreboardLibrary(this);
        } catch (NoPacketAdapterAvailableException exception) {
            this.getLogger().warning("No scoreboard packet adapter for this server version - scoreboards are disabled");
            this.scoreboardLibrary = new NoopScoreboardLibrary();
        }

        this.rankService = new RankService(this);
        // nicks only on game servers that play rounds
        this.nickManager = new NickManager(this, serverType == ServerType.GAME_SERVER && !SetupMode.isRequested());
        Bukkit.getPluginManager().registerEvents(this.nickManager, this);

        // coin changes happen off the main thread - hand them over as Bukkit event
        this.api.coins().addListener((uniqueId, newBalance) -> Tasks.sync(() -> {
            Player player = Bukkit.getPlayer(uniqueId);
            if (player != null) {
                Bukkit.getPluginManager().callEvent(new PlayerCoinsChangeEvent(player, newBalance));
            }
        }));

        Bukkit.getPluginManager().registerEvents(new PlayerConnectionListener(this), this);
        if (this.getConfig().getBoolean("disable-advancements", true)) {
            Bukkit.getPluginManager().registerEvents(new AdvancementListener(), this);
        }
        this.networkListener = new NetworkEventListener(this);

        // a setup server started from the lobby stops once the admin has left for a while
        if (SetupMode.isRequested()) {
            this.getLogger().info("Started in setup mode");
            IdleShutdown.start(this, this.getConfig().getInt("setup-idle-minutes", 10), () -> true);
        } else if (serverType == ServerType.GAME_SERVER) {
            // servers are started on request: one nobody joins (or everybody left before the round) stops again
            IdleShutdown.start(this, this.getConfig().getInt("game-idle-minutes", 5), network::isJoinable);
        }

        this.register("coins", new CoinsCommand());
        this.register("joinme", new JoinMeCommand(this));
        this.register("friend", new FriendCommand());
        this.register("party", new PartyCommand());
        this.register("clan", new ClanCommand());
        this.register("cosmeticdebug", new CosmeticDebugCommand(this));
        this.register("nickskin", new NickSkinCommand(this));
        this.register("nicklist", new NickListCommand(this));
        this.register("match", new MatchCommand());

        // the first tick runs once the server is done starting: from now on it accepts players
        Bukkit.getScheduler().runTask(this, network::markReady);
    }

    @Override
    public void onDisable() {
        if (this.npcManager != null) {
            this.npcManager.removeAll();
        }
        if (this.networkListener != null) {
            this.networkListener.unregister();
        }
        if (this.cosmeticManager != null) {
            Bukkit.getOnlinePlayers().forEach(this.cosmeticManager::unload);
        }
        if (this.rankService != null) {
            this.rankService.close();
        }
        if (this.scoreboardLibrary != null) {
            this.scoreboardLibrary.close();
        }
        if (this.network != null) {
            this.network.close();
        }
        CrimxAPI.shutdown();
    }

    private void register(String name, TabExecutor executor) {
        PluginCommand command = Objects.requireNonNull(this.getCommand(name), name);
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    /**
     * @return {@code true} for tasks with {@code lobby: true} in CrimxCloud, and for the tasks listed
     * under {@code lobby-tasks}
     */
    public boolean isLobbyTask(String taskName) {
        if (this.lobbyTasks.stream().anyMatch(task -> task.equalsIgnoreCase(taskName))) {
            return true;
        }
        if (this.network == null) {
            return false;
        }
        if (taskName.equalsIgnoreCase(this.network.getCurrentTaskName())) {
            return this.network.isLobby();
        }
        return this.network.getServers().stream().anyMatch(server -> server.lobby() && server.task().equalsIgnoreCase(taskName));
    }

    public CrimxAPI getApi() {
        return this.api;
    }

    public CosmeticManager getCosmeticManager() {
        return this.cosmeticManager;
    }

    /**
     * Shared scoreboard-library instance (packet based sidebars and teams).
     */
    public ScoreboardLibrary getScoreboardLibrary() {
        return this.scoreboardLibrary;
    }

    /**
     * Ranks from LuckPerms: display names, tab list and name tags.
     */
    public NickManager getNickManager() {
        return this.nickManager;
    }

    public RankService getRankService() {
        return this.rankService;
    }

    public NpcManager getNpcManager() {
        return this.npcManager;
    }
}
