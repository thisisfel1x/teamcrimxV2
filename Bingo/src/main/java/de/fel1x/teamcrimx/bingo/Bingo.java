package de.fel1x.teamcrimx.bingo;

import de.fel1x.teamcrimx.bingo.command.BackpackCommand;
import de.fel1x.teamcrimx.bingo.command.ItemsCommand;
import de.fel1x.teamcrimx.bingo.command.SetupCommand;
import de.fel1x.teamcrimx.bingo.command.SkipItemCommand;
import de.fel1x.teamcrimx.bingo.command.StartCommand;
import de.fel1x.teamcrimx.bingo.game.BingoSize;
import de.fel1x.teamcrimx.bingo.listener.BingoChatRules;
import de.fel1x.teamcrimx.bingo.listener.GameListener;
import de.fel1x.teamcrimx.bingo.listener.InteractListener;
import de.fel1x.teamcrimx.bingo.listener.ProtectionListener;
import de.fel1x.teamcrimx.bingo.map.CardMaps;
import de.fel1x.teamcrimx.bingo.map.ItemTextures;
import de.fel1x.teamcrimx.bingo.map.MapPool;
import de.fel1x.teamcrimx.bingo.stats.BingoStats;
import de.fel1x.teamcrimx.bingo.world.GameWorld;
import de.fel1x.teamcrimx.bingo.world.WorldGenerationQueue;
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
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsRepository;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;

/**
 * Bingo: teams race to find the nine items of their card.
 * <p>
 * A game server runs several rounds at once ({@link BingoMatch}, managed by the
 * {@link MatchManager}); every round generates its own world, one generation at a time
 * ({@link WorldGenerationQueue}). The waiting lobby of every round is a copy of the slime world
 * {@code bingo_lobby}, so the server runs on AdvancedSlimePaper. A server with
 * {@code setup-server: true} (or started with {@code /setupserver bingo}) plays no rounds and is
 * used to set up the waiting lobby ({@code /setup}).
 */
public final class Bingo extends JavaPlugin implements MatchGame<BingoMatch> {

    /** GridFS bucket of the waiting lobby world */
    public static final String LOBBY_BUCKET = "bingo_lobby";

    private StatsRepository statsService;
    private ItemTextures textures;
    private MapPool mapPool;
    private NamespacedKey cardKey;
    private WaitingLobby waitingLobby;
    private MatchLobbies lobbies;
    private WorldGenerationQueue worldQueue;
    private BingoSize defaultSize;
    private boolean setupServer;
    private @Nullable MatchManager<BingoMatch> matchManager;

    @Override
    public void onEnable() {
        this.saveDefaultConfig();

        this.statsService = BingoStats.createRepository();
        this.textures = new ItemTextures(this, this.getConfig().getBoolean("map.download-textures", true));
        this.mapPool = new MapPool();
        this.cardKey = CardMaps.cardKey(this);
        this.waitingLobby = new WaitingLobby(this, () -> this.statsService.getTop(3));
        this.lobbies = new MatchLobbies(this, this.waitingLobby, LOBBY_BUCKET);
        this.worldQueue = new WorldGenerationQueue();
        BingoSize configured = BingoSize.byName(this.getConfig().getString("default-size", "4x2"));
        this.defaultSize = configured != null ? configured : BingoSize.SIZE_4x2;

        this.register("items", new ItemsCommand(this));
        this.register("backpack", new BackpackCommand(this));
        this.register("skipitem", new SkipItemCommand(this));
        this.register("stats", BingoStats.createCommand(this));
        this.register("start", new StartCommand(this));
        this.register("setup", new SetupCommand(this));

        // setup server: by config or started by an admin with /setupserver in the lobby
        if (this.getConfig().getBoolean("setup-server", false) || SetupMode.isRequested()) {
            this.setupServer = true;
            this.waitingLobby.load();
            CrimxAPI.get().network().publishServerState("Setup", 20, false, Map.of("mode", "setup"));
            this.getLogger().info("Running as setup server - no rounds are played");
            return;
        }

        GameWorld.deleteLeftovers(this);
        this.textures.loadAsync();
        // team prefixes replace the rank name tags on this server
        CrimxPaper.getInstance().getRankService().setNameTagsEnabled(false);
        // before the match manager: its death message handler forwards what the game set
        Bukkit.getPluginManager().registerEvents(new ProtectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GameListener(this), this);
        Bukkit.getPluginManager().registerEvents(new InteractListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GameChatListener(new BingoChatRules(this)), this);
        this.matchManager = new MatchManager<>(this, MatchSettings.fromConfig(this.getConfig().getConfigurationSection("matches"),
                this.getConfig().getString("lobby-task", "Lobby")), this);
        this.getLogger().info("Running matches, default size " + this.defaultSize.getName());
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

    // ---------------------------------------------------------------- matches

    @Override
    public BingoMatch createMatch(MatchContext context) {
        return new BingoMatch(this, context);
    }

    @Override
    public MatchSpec defaultSpec() {
        return new MatchSpec(null, "bingo-" + this.defaultSize.getName(), Map.of("size", this.defaultSize.getName()));
    }

    @Override
    public MatchLobbies lobbies() {
        return this.lobbies;
    }

    /** @return the match manager, {@code null} on the setup server */
    public @Nullable MatchManager<BingoMatch> getMatches() {
        return this.matchManager;
    }

    /** @return the match the player is in (or waits for), {@code null} on the setup server or in no match */
    public @Nullable BingoMatch getMatch(Player player) {
        return this.matchManager != null ? this.matchManager.byPlayer(player) : null;
    }

    /** @return the match a world belongs to */
    public @Nullable BingoMatch getMatch(World world) {
        return this.matchManager != null ? this.matchManager.byWorld(world) : null;
    }

    /** @return the match the world of an entity belongs to */
    public @Nullable BingoMatch getMatch(Entity entity) {
        return this.matchManager != null ? this.matchManager.byEntity(entity) : null;
    }

    // ---------------------------------------------------------------- access

    public boolean isSetupServer() {
        return this.setupServer;
    }

    public StatsRepository getStatsService() {
        return this.statsService;
    }

    public ItemTextures getTextures() {
        return this.textures;
    }

    public MapPool getMapPool() {
        return this.mapPool;
    }

    /** @return the key which marks bingo cards, the same in every match */
    public NamespacedKey getCardKey() {
        return this.cardKey;
    }

    public WaitingLobby getWaitingLobby() {
        return this.waitingLobby;
    }

    public MatchLobbies getLobbies() {
        return this.lobbies;
    }

    public WorldGenerationQueue getWorldQueue() {
        return this.worldQueue;
    }

    public BingoSize getDefaultSize() {
        return this.defaultSize;
    }

    /** @return the {@code world} section of the config (radius, biome scale, parallel chunks) */
    public ConfigurationSection getWorldConfig() {
        ConfigurationSection section = this.getConfig().getConfigurationSection("world");
        return section != null ? section : new MemoryConfiguration();
    }
}
