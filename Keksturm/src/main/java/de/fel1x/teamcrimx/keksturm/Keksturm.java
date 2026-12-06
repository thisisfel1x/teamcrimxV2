package de.fel1x.teamcrimx.keksturm;

import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.game.SetupMode;
import de.fel1x.teamcrimx.crimxpaper.game.WaitingLobby;
import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatListener;
import de.fel1x.teamcrimx.crimxpaper.game.combat.LegacyCombat;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchContext;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchGame;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchLobbies;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchManager;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchSettings;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchSpec;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsRepository;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimers;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.world.SlimeMaps;
import de.fel1x.teamcrimx.keksturm.arena.ArenaRepository;
import de.fel1x.teamcrimx.keksturm.arena.MachineStructures;
import de.fel1x.teamcrimx.keksturm.arena.Variant;
import de.fel1x.teamcrimx.keksturm.command.AddCookiesCommand;
import de.fel1x.teamcrimx.keksturm.command.KeksturmCommand;
import de.fel1x.teamcrimx.keksturm.command.StartCommand;
import de.fel1x.teamcrimx.keksturm.command.ToggleCommand;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.item.SpecialItem;
import de.fel1x.teamcrimx.keksturm.item.SpecialItemListener;
import de.fel1x.teamcrimx.keksturm.listener.BlockListener;
import de.fel1x.teamcrimx.keksturm.listener.CombatListener;
import de.fel1x.teamcrimx.keksturm.listener.InteractListener;
import de.fel1x.teamcrimx.keksturm.listener.KtChatRules;
import de.fel1x.teamcrimx.keksturm.listener.ProgressListener;
import de.fel1x.teamcrimx.keksturm.listener.ProtectionListener;
import de.fel1x.teamcrimx.keksturm.setup.SetupListener;
import de.fel1x.teamcrimx.keksturm.setup.SetupManager;
import de.fel1x.teamcrimx.keksturm.stats.KtStats;
import de.fel1x.teamcrimx.keksturm.timer.SetupTimer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Keksturm on AdvancedSlimePaper: teams collect cookies, buy machines and upgrades and let their
 * apprentice fill their tower. The first team with a full tower wins, after the time limit the round
 * ends as a draw.
 * <p>
 * A game server runs several rounds at once ({@link KtMatch}, managed by the {@link MatchManager});
 * every round loads a copy of its map from the database. A server with {@code setup-server: true}
 * plays no rounds and is used to set up maps ({@link SetupManager}).
 */
public final class Keksturm extends JavaPlugin implements MatchGame<KtMatch> {

    public static final Component PREFIX = Prefix.KEKSTURM;
    public static final String MAP_VOTE_PERMISSION = "keksturm.mapvote";
    /** GridFS bucket and world name prefix of the maps */
    public static final String MAP_BUCKET = "keksturm_maps";
    public static final String WORLD_PREFIX = "kt_";
    /** GridFS bucket of the waiting lobby world */
    public static final String LOBBY_BUCKET = "keksturm_lobby";
    /** a player killed by the void within this time counts as a kill of the last attacker */
    public static final long COMBAT_TAG_MILLIS = 10_000;

    private static Keksturm instance;

    private KtConfig config;
    private ArenaRepository arenas;
    private SlimeMaps mapWorlds;
    private MachineStructures machineStructures;
    private StatsRepository statsService;
    private WaitingLobby waitingLobby;
    private MatchLobbies lobbies;
    private Variant defaultVariant;
    /** maps read once from the database; every round loads its own copy */
    private final Map<String, SlimeWorld> mapCache = new ConcurrentHashMap<>();

    private @Nullable SetupManager setupManager;
    private @Nullable MatchManager<KtMatch> matchManager;
    /** only the setup server has a server wide state */
    private final GameTimers<Gamestate> setupTimers = new GameTimers<>(Gamestate.SETUP, () -> {
    });

    public static Keksturm getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        this.saveDefaultConfig();
        this.config = KtConfig.load(this.getConfig(), this.getLogger());
        CookieItems.init(this, this.config.getCookieBlock());
        SpecialItem.init(this);

        this.arenas = new ArenaRepository();
        this.mapWorlds = new SlimeMaps(MAP_BUCKET, WORLD_PREFIX);
        this.machineStructures = new MachineStructures();
        this.statsService = KtStats.createRepository();
        this.waitingLobby = new WaitingLobby(this, () -> this.statsService.getTop(3));
        this.lobbies = new MatchLobbies(this, this.waitingLobby, LOBBY_BUCKET);
        Variant configured = Variant.byName(this.getConfig().getString("default-variant", "4x2"));
        this.defaultVariant = configured != null ? configured : Variant.V4x2;

        this.register("keksturm", new KeksturmCommand(this));
        this.register("start", new StartCommand(this));
        this.register("stats", KtStats.createCommand(this));
        this.register("toggleparticle", new ToggleCommand(this, true));
        this.register("toggledescription", new ToggleCommand(this, false));
        this.register("addcookies", new AddCookiesCommand(this));
        this.loadStructures();

        // setup server: by config or started by an admin with /setupserver in the lobby
        if (this.config.isSetupServer() || SetupMode.isRequested()) {
            this.setupManager = new SetupManager(this);
            Bukkit.getPluginManager().registerEvents(new SetupListener(this.setupManager), this);
            this.setupTimers.start(new SetupTimer(this));
            CrimxAPI.get().network().publishServerState("Setup", 20, false, Map.of("variant", "setup"));
            this.getLogger().info("Running as setup server - no rounds are played");
            return;
        }

        // team prefixes replace the rank name tags on this server
        CrimxPaper.getInstance().getRankService().setNameTagsEnabled(false);
        this.registerGameListeners();
        this.matchManager = new MatchManager<>(this, MatchSettings.fromConfig(this.getConfig().getConfigurationSection("matches"),
                this.config.getLobbyTask()), this);
        this.getLogger().info("Running matches, default variant " + this.defaultVariant.getName());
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
        PluginCommand command = Objects.requireNonNull(this.getCommand(name), name);
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    private void registerGameListeners() {
        Bukkit.getPluginManager().registerEvents(new ProtectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new BlockListener(this), this);
        Bukkit.getPluginManager().registerEvents(new CombatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new InteractListener(this), this);
        Bukkit.getPluginManager().registerEvents(new SpecialItemListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ProgressListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GameChatListener(new KtChatRules(this)), this);
        if (this.config.isLegacyCombat()) {
            Bukkit.getPluginManager().registerEvents(new LegacyCombat(), this);
        }
    }

    // the structures are shared by all matches
    private void loadStructures() {
        CrimxAPI.get().async(this.machineStructures::read).whenComplete((data, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                this.getLogger().log(Level.WARNING, "Machine structures could not be loaded - machines are single blocks", throwable);
                return;
            }
            this.machineStructures.apply(data, this.getLogger());
        }));
    }

    // ---------------------------------------------------------------- matches

    @Override
    public KtMatch createMatch(MatchContext context) {
        return new KtMatch(this, context);
    }

    @Override
    public MatchSpec defaultSpec() {
        return new MatchSpec(null, "keksturm-" + this.defaultVariant.getName(), Map.of("variant", this.defaultVariant.getName()));
    }

    @Override
    public MatchLobbies lobbies() {
        return this.lobbies;
    }

    /** @return the match manager, {@code null} on the setup server */
    public @Nullable MatchManager<KtMatch> getMatches() {
        return this.matchManager;
    }

    /** @return the match the player is in, {@code null} on the setup server or in no match */
    public @Nullable KtMatch getMatch(Player player) {
        return this.matchManager != null ? this.matchManager.byPlayer(player) : null;
    }

    /** @return the match a world belongs to */
    public @Nullable KtMatch getMatch(World world) {
        return this.matchManager != null ? this.matchManager.byWorld(world) : null;
    }

    /** @return the match the world of an entity belongs to */
    public @Nullable KtMatch getMatch(Entity entity) {
        return this.matchManager != null ? this.matchManager.byEntity(entity) : null;
    }

    /**
     * Reads a map from the database, once per server (blocking).
     */
    public SlimeWorld readMap(String name) {
        return this.mapCache.computeIfAbsent(name.toLowerCase(Locale.ROOT), key -> this.mapWorlds.read(name, true));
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
        world.setGameRule(GameRules.KEEP_INVENTORY, true);
        world.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        world.setGameRule(GameRules.MOB_GRIEFING, false);
        world.setGameRule(GameRules.LOCATOR_BAR, false);
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
        world.setGameRule(GameRules.TNT_EXPLOSION_DROP_DECAY, false);
    }

    // ---------------------------------------------------------------- getters

    public boolean isSetupServer() {
        return this.setupManager != null;
    }

    public Variant getDefaultVariant() {
        return this.defaultVariant;
    }

    public KtConfig getKtConfig() {
        return this.config;
    }

    public ArenaRepository getArenas() {
        return this.arenas;
    }

    public SlimeMaps getMapWorlds() {
        return this.mapWorlds;
    }

    public MachineStructures getMachineStructures() {
        return this.machineStructures;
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
}
