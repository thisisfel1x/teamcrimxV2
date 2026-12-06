package de.fel1x.teamcrimx.bedwars;

import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.bedwars.arena.ArenaRepository;
import de.fel1x.teamcrimx.bedwars.command.BedWarsCommand;
import de.fel1x.teamcrimx.bedwars.command.StartCommand;
import de.fel1x.teamcrimx.bedwars.game.GameMode;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.bedwars.listener.BedWarsChatRules;
import de.fel1x.teamcrimx.bedwars.listener.BlockListener;
import de.fel1x.teamcrimx.bedwars.listener.CombatListener;
import de.fel1x.teamcrimx.bedwars.listener.InteractListener;
import de.fel1x.teamcrimx.bedwars.listener.ProtectionListener;
import de.fel1x.teamcrimx.bedwars.setup.SetupListener;
import de.fel1x.teamcrimx.bedwars.setup.SetupManager;
import de.fel1x.teamcrimx.bedwars.shop.Currency;
import de.fel1x.teamcrimx.bedwars.shop.ShopGui;
import de.fel1x.teamcrimx.bedwars.special.InvisibilityListener;
import de.fel1x.teamcrimx.bedwars.special.SpecialItem;
import de.fel1x.teamcrimx.bedwars.special.SpecialItemListener;
import de.fel1x.teamcrimx.bedwars.stats.BedWarsStats;
import de.fel1x.teamcrimx.bedwars.timer.SetupTimer;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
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
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimers;
import de.fel1x.teamcrimx.crimxpaper.world.SlimeMaps;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Villager;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Classic BedWars (bronze, iron, gold) on AdvancedSlimePaper.
 * <p>
 * A game server runs several rounds at once ({@link BedWarsMatch}, managed by the
 * {@link MatchManager}); every round loads a copy of its map from the database. A server with
 * {@code setup-server: true} plays no rounds and is used to import and set up maps
 * ({@link SetupManager}).
 */
public final class BedWars extends JavaPlugin implements MatchGame<BedWarsMatch> {

    public static final Component PREFIX = Prefix.BEDWARS;
    public static final String MAP_VOTE_PERMISSION = "bedwars.mapvote";
    /** GridFS bucket and world name prefix of the maps */
    public static final String MAP_BUCKET = "bedwars_maps";
    public static final String WORLD_PREFIX = "bw_";
    /** GridFS bucket of the waiting lobby world */
    public static final String LOBBY_BUCKET = "bedwars_lobby";
    /** a player killed by void or fall damage counts as a kill of the last attacker within this time */
    public static final long COMBAT_TAG_MILLIS = 10_000;

    private static BedWars instance;

    private ArenaRepository arenas;
    private SlimeMaps mapWorlds;
    private StatsRepository statsService;
    private WaitingLobby waitingLobby;
    private MatchLobbies lobbies;
    private ShopGui shopGui;
    private NamespacedKey shopKey;
    private GameMode defaultMode;
    /** maps read once from the database; every round loads its own copy */
    private final Map<String, SlimeWorld> mapCache = new ConcurrentHashMap<>();

    private @Nullable SetupManager setupManager;
    private @Nullable MatchManager<BedWarsMatch> matchManager;
    /** only the setup server has a server wide state */
    private final GameTimers<Gamestate> setupTimers = new GameTimers<>(Gamestate.SETUP, () -> {
    });

    public static BedWars getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        this.saveDefaultConfig();
        Currency.init(this);
        SpecialItem.init(this);
        this.shopKey = new NamespacedKey(this, "bw_shop");

        this.arenas = new ArenaRepository();
        this.mapWorlds = new SlimeMaps(MAP_BUCKET, WORLD_PREFIX);
        this.statsService = BedWarsStats.createRepository();
        this.waitingLobby = new WaitingLobby(this, () -> this.statsService.getTop(3));
        this.lobbies = new MatchLobbies(this, this.waitingLobby, LOBBY_BUCKET);
        this.shopGui = new ShopGui();
        GameMode configured = GameMode.byName(this.getConfig().getString("default-mode", "4x2"));
        this.defaultMode = configured != null ? configured : GameMode.MODE_4x2;

        this.register("bedwars", new BedWarsCommand(this));
        this.register("start", new StartCommand(this));
        this.register("stats", BedWarsStats.createCommand(this));

        // setup server: by config or started by an admin with /setupserver in the lobby
        if (this.getConfig().getBoolean("setup-server", false) || SetupMode.isRequested()) {
            this.setupManager = new SetupManager(this);
            Bukkit.getPluginManager().registerEvents(new SetupListener(this, this.setupManager), this);
            this.setupTimers.start(new SetupTimer(this));
            CrimxAPI.get().network().publishServerState("Setup", 20, false, Map.of("mode", "setup"));
            this.getLogger().info("Running as setup server - no rounds are played");
            return;
        }

        // team prefixes replace the rank name tags on this server
        CrimxPaper.getInstance().getRankService().setNameTagsEnabled(false);
        this.registerGameListeners();
        this.matchManager = new MatchManager<>(this, MatchSettings.fromConfig(this.getConfig().getConfigurationSection("matches"),
                this.getConfig().getString("lobby-task", "Lobby")), this);
        this.getLogger().info("Running matches, default mode " + this.defaultMode.getName());
    }

    @Override
    public void onDisable() {
        if (this.matchManager != null) {
            this.matchManager.shutdown();
        }
        this.setupTimers.stop();
        if (this.setupManager != null) {
            this.setupManager.closeAll();
        }
    }

    private void register(String name, TabExecutor executor) {
        Objects.requireNonNull(this.getCommand(name), name).setExecutor(executor);
        Objects.requireNonNull(this.getCommand(name), name).setTabCompleter(executor);
    }

    private void registerGameListeners() {
        Bukkit.getPluginManager().registerEvents(new ProtectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new BlockListener(this), this);
        Bukkit.getPluginManager().registerEvents(new CombatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new InteractListener(this), this);
        Bukkit.getPluginManager().registerEvents(new SpecialItemListener(this), this);
        Bukkit.getPluginManager().registerEvents(new InvisibilityListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GameChatListener(new BedWarsChatRules(this)), this);
    }

    // ---------------------------------------------------------------- matches

    @Override
    public BedWarsMatch createMatch(MatchContext context) {
        return new BedWarsMatch(this, context);
    }

    @Override
    public MatchSpec defaultSpec() {
        return new MatchSpec(null, "bedwars-" + this.defaultMode.getName(), Map.of("mode", this.defaultMode.getName()));
    }

    @Override
    public MatchLobbies lobbies() {
        return this.lobbies;
    }

    /** @return the match manager, {@code null} on the setup server */
    public @Nullable MatchManager<BedWarsMatch> getMatches() {
        return this.matchManager;
    }

    /** @return the match the player is in, {@code null} on the setup server or in no match */
    public @Nullable BedWarsMatch getMatch(org.bukkit.entity.Player player) {
        return this.matchManager != null ? this.matchManager.byPlayer(player) : null;
    }

    /** @return the match a world belongs to */
    public @Nullable BedWarsMatch getMatch(World world) {
        return this.matchManager != null ? this.matchManager.byWorld(world) : null;
    }

    /** @return the match the world of an entity belongs to */
    public @Nullable BedWarsMatch getMatch(Entity entity) {
        return this.matchManager != null ? this.matchManager.byEntity(entity) : null;
    }

    /**
     * Reads a map from the database, once per server (blocking).
     */
    public SlimeWorld readMap(String name) {
        return this.mapCache.computeIfAbsent(name.toLowerCase(java.util.Locale.ROOT), key -> this.mapWorlds.read(name, true));
    }

    /** Game rules of a map world */
    public static void prepareWorld(World world) {
        world.setAutoSave(false);
        world.setDifficulty(Difficulty.NORMAL);
        world.setTime(6000);
        world.setStorm(false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.SPAWN_MONSTERS, false);
        world.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
        world.setGameRule(GameRules.KEEP_INVENTORY, false);
        world.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        world.setGameRule(GameRules.MOB_GRIEFING, false);
        world.setGameRule(GameRules.LOCATOR_BAR, false);
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
        world.setGameRule(GameRules.TNT_EXPLOSION_DROP_DECAY, false);
    }

    public boolean isShop(Entity entity) {
        return entity instanceof Villager && entity.getPersistentDataContainer().has(this.shopKey);
    }

    // ---------------------------------------------------------------- getters

    public boolean isSetupServer() {
        return this.setupManager != null;
    }

    public @Nullable GameTimer<?, Gamestate> getSetupTimer() {
        return this.setupTimers.current();
    }

    public GameMode getDefaultMode() {
        return this.defaultMode;
    }

    public NamespacedKey getShopKey() {
        return this.shopKey;
    }

    public ArenaRepository getArenas() {
        return this.arenas;
    }

    public SlimeMaps getMapWorlds() {
        return this.mapWorlds;
    }

    public StatsRepository getStatsService() {
        return this.statsService;
    }

    public WaitingLobby getWaitingLobby() {
        return this.waitingLobby;
    }

    public MatchLobbies getLobbies() {
        return this.lobbies;
    }

    public @Nullable SetupManager getSetupManager() {
        return this.setupManager;
    }

    public ShopGui getShopGui() {
        return this.shopGui;
    }
}
