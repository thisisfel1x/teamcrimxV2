package de.fel1x.teamcrimx.mlgwars;

import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardReader;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.game.SetupMode;
import de.fel1x.teamcrimx.crimxpaper.game.WaitingLobby;
import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatListener;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchContext;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchGame;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchLobbies;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchManager;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchSettings;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchSpec;
import de.fel1x.teamcrimx.mlgwars.commands.ForceModeCommand;
import de.fel1x.teamcrimx.mlgwars.commands.ItemMultiplierCommand;
import de.fel1x.teamcrimx.mlgwars.commands.SetupCommand;
import de.fel1x.teamcrimx.mlgwars.commands.StartCommand;
import de.fel1x.teamcrimx.mlgwars.inventories.KitInventory;
import de.fel1x.teamcrimx.mlgwars.kit.rework.InventoryKitManager;
import de.fel1x.teamcrimx.mlgwars.listener.CombatListener;
import de.fel1x.teamcrimx.mlgwars.listener.InteractListener;
import de.fel1x.teamcrimx.mlgwars.listener.MlgWarsChatRules;
import de.fel1x.teamcrimx.mlgwars.listener.MoveListener;
import de.fel1x.teamcrimx.mlgwars.listener.ProtectionListener;
import de.fel1x.teamcrimx.mlgwars.maphandler.MapManager;
import de.fel1x.teamcrimx.mlgwars.stats.StatsService;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;

/**
 * MlgWars on AdvancedSlimePaper.
 * <p>
 * A game server runs several rounds at once ({@link MlgWarsMatch}, managed by the
 * {@link MatchManager}); every round loads a copy of its map from the database. A server with
 * {@code setup-server: true} (or started with {@code /setupserver mlgwars}) plays no rounds and is
 * used to set up maps and the waiting lobby ({@code /setup}).
 */
public final class MlgWars extends JavaPlugin implements MatchGame<MlgWarsMatch> {

    public static final String MAP_VOTE_PERMISSION = "mlgwars.mapvote";
    /** GridFS bucket of the waiting lobby world */
    public static final String LOBBY_BUCKET = "mlgwars_lobby";

    private static MlgWars instance;

    private final List<Clipboard> trapperCages = new ArrayList<>();

    private StatsService statsService;
    private InventoryKitManager inventoryKitManager;
    private WaitingLobby lobbyWorld;
    private MatchLobbies lobbies;
    private MapManager mapManager;
    private KitInventory kitInventory;
    private boolean setupServer;
    private boolean defaultTeam;
    private @Nullable MatchManager<MlgWarsMatch> matchManager;

    public static MlgWars getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        this.saveDefaultConfig();

        this.statsService = new StatsService();
        this.inventoryKitManager = new InventoryKitManager();
        this.lobbyWorld = new WaitingLobby(this, () -> this.statsService.getRepository().getTop(3));
        this.lobbies = new MatchLobbies(this, this.lobbyWorld, LOBBY_BUCKET);
        this.mapManager = new MapManager(this);
        this.kitInventory = new KitInventory(this);
        this.defaultTeam = "team".equalsIgnoreCase(this.getConfig().getString("default-mode", "solo"));
        this.loadTrapperCages();

        this.register("start", new StartCommand(this));
        this.register("setup", new SetupCommand(this));
        this.register("stats", this.statsService.createCommand(this));
        this.register("forcemode", new ForceModeCommand(this));
        this.register("multiplier", new ItemMultiplierCommand(this));

        // setup server: by config or started by an admin with /setupserver in the lobby
        if (this.getConfig().getBoolean("setup-server", false) || SetupMode.isRequested()) {
            this.setupServer = true;
            this.lobbyWorld.load();
            CrimxAPI.get().async(this.mapManager::loadMaps).whenComplete((maps, throwable) -> {
                if (throwable != null) {
                    this.getLogger().log(Level.SEVERE, "Maps could not be read", throwable);
                }
            });
            CrimxAPI.get().network().publishServerState("Setup", 20, false, Map.of("mode", "setup"));
            this.getLogger().info("Running as setup server - no rounds are played");
            return;
        }

        // team prefixes replace the rank name tags on this server
        CrimxPaper.getInstance().getRankService().setNameTagsEnabled(false);
        // before the match manager: its death message handler forwards what the game set
        Bukkit.getPluginManager().registerEvents(new ProtectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new CombatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new InteractListener(this), this);
        Bukkit.getPluginManager().registerEvents(new MoveListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GameChatListener(new MlgWarsChatRules(this)), this);
        this.matchManager = new MatchManager<>(this, MatchSettings.fromConfig(this.getConfig().getConfigurationSection("matches"),
                this.getConfig().getString("lobby-task", "Lobby")), this);
        this.getLogger().info("Running matches, default mode " + (this.defaultTeam ? "team" : "solo"));
    }

    @Override
    public void onDisable() {
        if (this.matchManager != null) {
            this.matchManager.shutdown();
        }
    }

    private void register(String name, TabExecutor executor) {
        Objects.requireNonNull(this.getCommand(name), name).setExecutor(executor);
        Objects.requireNonNull(this.getCommand(name), name).setTabCompleter(executor);
    }

    private void loadTrapperCages() {
        File[] files = new File(this.getDataFolder(), "schematics/trapper").listFiles();
        if (files == null || files.length == 0) {
            this.getLogger().warning("Keine Schematics für das Trapper-Kit gefunden (schematics/trapper)");
            return;
        }
        for (File file : files) {
            ClipboardFormat format = ClipboardFormats.findByFile(file);
            if (format == null) {
                continue;
            }
            try (ClipboardReader reader = format.getReader(new FileInputStream(file))) {
                this.trapperCages.add(reader.read());
            } catch (Exception exception) {
                this.getLogger().log(Level.WARNING, "Could not read schematic " + file.getName(), exception);
            }
        }
    }

    // ---------------------------------------------------------------- matches

    @Override
    public MlgWarsMatch createMatch(MatchContext context) {
        return new MlgWarsMatch(this, context);
    }

    @Override
    public MatchSpec defaultSpec() {
        return new MatchSpec(null, this.defaultTeam ? "mlgwars-team" : "mlgwars-solo", Map.of("team", this.defaultTeam));
    }

    @Override
    public MatchLobbies lobbies() {
        return this.lobbies;
    }

    /** @return the match manager, {@code null} on the setup server */
    public @Nullable MatchManager<MlgWarsMatch> getMatches() {
        return this.matchManager;
    }

    /** @return the match the player is in, {@code null} on the setup server or in no match */
    public @Nullable MlgWarsMatch getMatch(Player player) {
        return this.matchManager != null ? this.matchManager.byPlayer(player) : null;
    }

    /** @return the match a world belongs to */
    public @Nullable MlgWarsMatch getMatch(World world) {
        return this.matchManager != null ? this.matchManager.byWorld(world) : null;
    }

    /** @return the match the world of an entity belongs to */
    public @Nullable MlgWarsMatch getMatch(Entity entity) {
        return this.matchManager != null ? this.matchManager.byEntity(entity) : null;
    }

    // ---------------------------------------------------------------- access

    public boolean isSetupServer() {
        return this.setupServer;
    }

    public StatsService getStatsService() {
        return this.statsService;
    }

    public InventoryKitManager getInventoryKitManager() {
        return this.inventoryKitManager;
    }

    public WaitingLobby getLobbyWorld() {
        return this.lobbyWorld;
    }

    public MatchLobbies getLobbies() {
        return this.lobbies;
    }

    public MapManager getMapManager() {
        return this.mapManager;
    }

    public KitInventory getKitInventory() {
        return this.kitInventory;
    }

    public List<Clipboard> getAllPossibleTrapperCages() {
        return this.trapperCages;
    }
}
