package de.fel1x.teamcrimx.keksturm;

import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.game.GamePlayers;
import de.fel1x.teamcrimx.crimxpaper.game.SetupMode;
import de.fel1x.teamcrimx.crimxpaper.game.WaitingLobby;
import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatListener;
import de.fel1x.teamcrimx.crimxpaper.game.combat.LegacyCombat;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsRepository;
import de.fel1x.teamcrimx.crimxpaper.game.team.PartyTeams;
import de.fel1x.teamcrimx.crimxpaper.game.team.TeamSelectorGui;
import de.fel1x.teamcrimx.crimxpaper.game.timer.EndingTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimers;
import de.fel1x.teamcrimx.crimxpaper.game.vote.MapVote;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.crimxpaper.world.SlimeMaps;
import de.fel1x.teamcrimx.keksturm.arena.ArenaConfig;
import de.fel1x.teamcrimx.keksturm.arena.ArenaRepository;
import de.fel1x.teamcrimx.keksturm.arena.MachineStructures;
import de.fel1x.teamcrimx.keksturm.arena.Variant;
import de.fel1x.teamcrimx.keksturm.command.AddCookiesCommand;
import de.fel1x.teamcrimx.keksturm.command.KeksturmCommand;
import de.fel1x.teamcrimx.keksturm.command.StartCommand;
import de.fel1x.teamcrimx.keksturm.command.ToggleCommand;
import de.fel1x.teamcrimx.keksturm.config.KtConfig;
import de.fel1x.teamcrimx.keksturm.economy.CookieBlocks;
import de.fel1x.teamcrimx.keksturm.economy.CookieItems;
import de.fel1x.teamcrimx.keksturm.economy.GoldBlocks;
import de.fel1x.teamcrimx.keksturm.event.CookieRain;
import de.fel1x.teamcrimx.keksturm.event.LobbyTips;
import de.fel1x.teamcrimx.keksturm.event.ProgressTracker;
import de.fel1x.teamcrimx.keksturm.event.ProgressType;
import de.fel1x.teamcrimx.keksturm.game.ForceResult;
import de.fel1x.teamcrimx.keksturm.game.Gamestate;
import de.fel1x.teamcrimx.keksturm.game.KtGame;
import de.fel1x.teamcrimx.keksturm.game.KtPlayer;
import de.fel1x.teamcrimx.keksturm.game.KtTeam;
import de.fel1x.teamcrimx.keksturm.inventory.ForcemapInventory;
import de.fel1x.teamcrimx.keksturm.item.SpecialItem;
import de.fel1x.teamcrimx.keksturm.item.SpecialItemListener;
import de.fel1x.teamcrimx.keksturm.listener.BlockListener;
import de.fel1x.teamcrimx.keksturm.listener.CombatListener;
import de.fel1x.teamcrimx.keksturm.listener.ConnectionListener;
import de.fel1x.teamcrimx.keksturm.listener.InteractListener;
import de.fel1x.teamcrimx.keksturm.listener.KtChatRules;
import de.fel1x.teamcrimx.keksturm.listener.ProgressListener;
import de.fel1x.teamcrimx.keksturm.listener.ProtectionListener;
import de.fel1x.teamcrimx.keksturm.machine.MachineManager;
import de.fel1x.teamcrimx.keksturm.scoreboard.ScoreboardHandler;
import de.fel1x.teamcrimx.keksturm.setup.SetupListener;
import de.fel1x.teamcrimx.keksturm.setup.SetupManager;
import de.fel1x.teamcrimx.keksturm.shop.BankerGui;
import de.fel1x.teamcrimx.keksturm.shop.BuilderGui;
import de.fel1x.teamcrimx.keksturm.shop.NpcManager;
import de.fel1x.teamcrimx.keksturm.shop.TraderGui;
import de.fel1x.teamcrimx.keksturm.shop.WitchGui;
import de.fel1x.teamcrimx.keksturm.stats.KtStats;
import de.fel1x.teamcrimx.keksturm.timer.GameLoop;
import de.fel1x.teamcrimx.keksturm.timer.IdleTimer;
import de.fel1x.teamcrimx.keksturm.timer.InGameTimer;
import de.fel1x.teamcrimx.keksturm.timer.LobbyTimer;
import de.fel1x.teamcrimx.keksturm.timer.PreparingTimer;
import de.fel1x.teamcrimx.keksturm.timer.SetupTimer;
import de.fel1x.teamcrimx.keksturm.tower.Tower;
import de.fel1x.teamcrimx.keksturm.tower.TowerBuilder;
import de.fel1x.teamcrimx.keksturm.upgrade.UpgradeEffects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.FireworkEffect;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * Keksturm on AdvancedSlimePaper: teams collect cookies, buy machines and upgrades and let their
 * apprentice fill their tower. The first team with a full tower wins, after the time limit the round
 * ends as a draw.
 * <p>
 * A game server loads one map of its variant read only from the database. A server with
 * {@code setup-server: true} plays no rounds and is used to set up maps ({@link SetupManager}).
 */
public final class Keksturm extends JavaPlugin implements Listener {

    public static final Component PREFIX = Prefix.KEKSTURM;
    public static final String MAP_VOTE_PERMISSION = "keksturm.mapvote";
    /** GridFS bucket and world name prefix of the maps */
    public static final String MAP_BUCKET = "keksturm_maps";
    public static final String WORLD_PREFIX = "kt_";
    /** a player killed by the void within this time counts as a kill of the last attacker */
    public static final long COMBAT_TAG_MILLIS = 10_000;

    private static Keksturm instance;

    private KtConfig config;
    private ArenaRepository arenas;
    private SlimeMaps mapWorlds;
    private MachineStructures machineStructures;
    private StatsRepository statsService;
    private WaitingLobby waitingLobby;
    private @Nullable SetupManager setupManager;

    private Variant variant;
    private @Nullable KtGame game;
    private ScoreboardHandler scoreboardHandler;
    private TeamSelectorGui<KtTeam> teamSelector;
    private PartyTeams<KtTeam> partyTeams;
    private ForcemapInventory forcemapInventory;
    private @Nullable MapVote<ArenaConfig> mapVote;
    private boolean mapLoading;

    private NpcManager npcs;
    private TraderGui traderGui;
    private WitchGui witchGui;
    private BankerGui bankerGui;
    private BuilderGui builderGui;
    private ProgressTracker progress;
    private MachineManager machineManager;
    private TowerBuilder towerBuilder;
    private UpgradeEffects upgradeEffects;
    private GoldBlocks goldBlocks;
    private CookieBlocks cookieBlocks;
    private CookieRain cookieRain;
    private LobbyTips lobbyTips;
    private @Nullable GameLoop gameLoop;
    private long roundStart;

    private final GameTimers<Gamestate> timers = new GameTimers<>(Gamestate.PREPARING, this::publishServerState);
    private boolean lobbyLoaded;
    private boolean forcedStart;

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

        this.register("keksturm", new KeksturmCommand(this));
        this.register("start", new StartCommand(this));
        this.register("stats", KtStats.createCommand(this));
        this.register("toggleparticle", new ToggleCommand(this, true));
        this.register("toggledescription", new ToggleCommand(this, false));
        this.register("addcookies", new AddCookiesCommand(this));

        // setup server: by config or started by an admin with /setupserver in the lobby
        if (this.config.isSetupServer() || SetupMode.isRequested()) {
            this.setupManager = new SetupManager(this);
            Bukkit.getPluginManager().registerEvents(new SetupListener(this.setupManager), this);
            this.loadStructures();
            this.startTimer(new SetupTimer(this));
            this.getLogger().info("Running as setup server - no rounds are played");
            return;
        }

        // team prefixes replace the rank name tags on this server
        CrimxPaper.getInstance().getRankService().setNameTagsEnabled(false);
        this.lobbyLoaded = this.waitingLobby.load();
        this.variant = this.chooseVariant();
        this.getLogger().info("Variant: " + this.variant.getName());

        this.npcs = new NpcManager(this);
        this.traderGui = new TraderGui(this);
        this.witchGui = new WitchGui(this);
        this.bankerGui = new BankerGui(this);
        this.builderGui = new BuilderGui(this);
        this.progress = new ProgressTracker(this);
        this.machineManager = new MachineManager(this);
        this.towerBuilder = new TowerBuilder(this);
        this.upgradeEffects = new UpgradeEffects(this);
        this.goldBlocks = new GoldBlocks(this);
        this.cookieBlocks = new CookieBlocks(this);
        this.cookieRain = new CookieRain(this);
        this.lobbyTips = new LobbyTips(this.config);

        Bukkit.getPluginManager().registerEvents(this, this);
        if (this.config.isLegacyCombat()) {
            Bukkit.getPluginManager().registerEvents(new LegacyCombat(), this);
        }
        this.startTimer(new PreparingTimer(this));
        this.loadStructures();
        this.loadMap();
    }

    // nobody joins while the map is loading (the game listeners are registered afterwards)
    @EventHandler
    public void on(AsyncPlayerPreLoginEvent event) {
        if (this.getGamestate() == Gamestate.PREPARING) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, Messages.error(PREFIX, "Die Map wird noch geladen"));
        }
    }

    @Override
    public void onDisable() {
        this.timers.stop();
        this.stopRoundTasks();
        if (this.scoreboardHandler != null) {
            this.scoreboardHandler.closeAll();
        }
        if (this.setupManager != null) {
            this.setupManager.closeAll();
        }
    }

    private void register(String name, TabExecutor executor) {
        PluginCommand command = Objects.requireNonNull(this.getCommand(name), name);
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    /**
     * The lobby requests a variant with the start property "variant"; otherwise the configured default is used.
     */
    private Variant chooseVariant() {
        Object requested = CrimxAPI.get().network().getStartProperties().get("variant");
        Variant variant = Variant.byName(requested != null ? requested.toString() : null);
        if (variant == null) {
            variant = Variant.byName(this.getConfig().getString("default-variant", "4x2"));
        }
        return variant != null ? variant : Variant.V4x2;
    }

    // ---------------------------------------------------------------- map

    private record LoadedMap(ArenaConfig arena, SlimeWorld world, List<ArenaConfig> maps) {
    }

    private void loadStructures() {
        CrimxAPI.get().async(this.machineStructures::read).whenComplete((data, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                this.getLogger().log(Level.WARNING, "Machine structures could not be loaded - machines are single blocks", throwable);
                return;
            }
            this.machineStructures.apply(data, this.getLogger());
        }));
    }

    /**
     * Picks a random map of the variant and loads it read only from the database. A start property
     * "map" forces a map.
     */
    private void loadMap() {
        Object forced = CrimxAPI.get().network().getStartProperties().get("map");
        CrimxAPI.get().async(() -> {
            List<ArenaConfig> all = this.arenas.findPlayable(this.variant);
            List<ArenaConfig> playable = all;
            if (forced != null) {
                playable = playable.stream().filter(arena -> arena.getName().equalsIgnoreCase(forced.toString())).toList();
            }
            if (playable.isEmpty()) {
                throw new IllegalStateException("No playable map for variant " + this.variant.getName());
            }
            ArenaConfig arena = playable.get(ThreadLocalRandom.current().nextInt(playable.size()));
            return new LoadedMap(arena, this.mapWorlds.read(arena.getName(), true), all);
        }).whenComplete((loaded, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                this.getLogger().log(Level.SEVERE, "No map could be loaded - the server stays closed", throwable);
                return;
            }
            World world = this.mapWorlds.load(loaded.world());
            this.prepareWorld(world);
            this.game = new KtGame(loaded.arena(), world);
            this.scoreboardHandler = new ScoreboardHandler(this, this.game);
            this.teamSelector = this.createTeamSelector();
            this.partyTeams = this.createPartyTeams();
            this.forcemapInventory = new ForcemapInventory(this, loaded.maps());
            // a map requested by the lobby is not voted on
            List<ArenaConfig> options = forced == null ? MapVote.candidates(loaded.arena(), loaded.maps(),
                    this.getConfig().getInt("map-vote.options", 5)) : null;
            this.mapVote = options != null ? new MapVote<>(PREFIX, MAP_VOTE_PERMISSION, options, ArenaConfig::getName, ArenaConfig::getBuilder) : null;
            this.registerGameListeners();
            this.getLogger().info("Map " + loaded.arena().getName() + " loaded");
            this.startTimer(new IdleTimer(this));
        }));
    }

    /**
     * Loads another map of the same variant before the round. The waiting players are in the lobby
     * world, so the map can simply be swapped; teams keep their players.
     */
    public ForceResult forceMap(ArenaConfig map) {
        KtGame game = this.getGame();
        if (this.isLocked()) {
            return ForceResult.TOO_LATE;
        }
        if (this.mapLoading) {
            return ForceResult.LOADING;
        }
        if (game.getArena().getName().equalsIgnoreCase(map.getName())) {
            return ForceResult.ALREADY_SELECTED;
        }
        if (this.mapVote != null) {
            this.mapVote.cancel();
        }
        this.swapMap(map, true);
        return ForceResult.SUCCESS;
    }

    /**
     * Ends the map vote (shortly before the teams are locked) and loads the winner if it is not the
     * current map. The round waits for the map if it is still loading.
     */
    public void finishMapVote() {
        if (this.mapVote == null || this.game == null) {
            return;
        }
        ArenaConfig winner = this.mapVote.finish();
        if (winner != null && !this.mapLoading && !winner.getName().equalsIgnoreCase(this.game.getArena().getName())) {
            this.swapMap(winner, false);
        }
    }

    public @Nullable MapVote<ArenaConfig> getMapVote() {
        return this.mapVote;
    }

    private void swapMap(ArenaConfig map, boolean announce) {
        KtGame game = this.getGame();
        this.mapLoading = true;
        CrimxAPI.get().async(() -> this.mapWorlds.read(map.getName(), true)).whenComplete((slimeWorld, throwable) -> Tasks.sync(() -> {
            this.mapLoading = false;
            if (throwable != null) {
                this.getLogger().log(Level.SEVERE, "Forced map " + map.getName() + " could not be loaded", throwable);
                Bukkit.broadcast(Messages.error(PREFIX, "Die Map ", Messages.hl(map.getName()), " konnte nicht geladen werden"));
                return;
            }
            if (!this.getGamestate().isLobbyPhase()) {
                return;
            }
            World old = game.getWorld();
            World world = this.mapWorlds.load(slimeWorld);
            this.prepareWorld(world);
            game.changeMap(map, world);
            Bukkit.unloadWorld(old, false);
            this.scoreboardHandler.updateMap();
            this.publishServerState();
            if (announce) {
                Bukkit.broadcast(Messages.info(PREFIX, "Die Map wurde zu ", Messages.hl(map.getName()),
                        Messages.text(" (von " + map.getBuilder() + ")", NamedTextColor.DARK_GRAY), " geändert"));
            }
        }));
    }

    private void prepareWorld(World world) {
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

    private void registerGameListeners() {
        Bukkit.getPluginManager().registerEvents(new ConnectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ProtectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new BlockListener(this), this);
        Bukkit.getPluginManager().registerEvents(new CombatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new InteractListener(this), this);
        Bukkit.getPluginManager().registerEvents(new SpecialItemListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ProgressListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GameChatListener(new KtChatRules(this)), this);
    }

    // ---------------------------------------------------------------- cloud

    /**
     * Tells the network whether players can be sent here: only while the server waits for players.
     * The lobby reads "variant" to find servers for its quick join.
     */
    public void publishServerState() {
        if (this.setupManager != null) {
            CrimxAPI.get().network().publishServerState("Setup", 20, false, Map.of("variant", "setup"));
            return;
        }
        boolean joinable = this.isPlayable() && this.getGamestate().isLobbyPhase();
        String map = this.game != null ? this.game.getArena().getName() : "Lädt";
        int slots = this.variant.getSlots();
        Bukkit.motd(Component.text(map));
        CrimxAPI.get().network().publishServerState(map + " " + this.variant.getName(), joinable ? slots : slots + 20, joinable,
                Map.of("variant", this.variant.getName(), "map", map));
    }

    // ---------------------------------------------------------------- lobby

    public void startTimer(GameTimer<?, Gamestate> next) {
        this.timers.start(next);
    }

    public @Nullable GameTimer<?, Gamestate> getTimer() {
        return this.timers.current();
    }

    public Gamestate getGamestate() {
        return this.timers.state();
    }

    private TeamSelectorGui<KtTeam> createTeamSelector() {
        return new TeamSelectorGui<>(PREFIX, new TeamSelectorGui.Handler<>() {
            @Override
            public @Nullable KtTeam getTeam(Player player) {
                KtPlayer ktPlayer = getGame().get(player);
                return ktPlayer != null ? ktPlayer.getTeam() : null;
            }

            @Override
            public boolean isKnown(Player player) {
                return getGame().get(player) != null;
            }

            @Override
            public boolean isLocked() {
                return Keksturm.this.isLocked();
            }

            @Override
            public void setTeam(Player player, KtTeam team) {
                Objects.requireNonNull(getGame().get(player)).setTeam(team);
                scoreboardHandler.setTeam(player, team);
            }
        }, this.getGame().getTeams());
    }

    private PartyTeams<KtTeam> createPartyTeams() {
        return new PartyTeams<>(new PartyTeams.Handler<>() {
            @Override
            public @Nullable KtTeam getTeam(Player player) {
                KtPlayer ktPlayer = getGame().get(player);
                return ktPlayer != null ? ktPlayer.getTeam() : null;
            }

            @Override
            public boolean isKnown(Player player) {
                return getGame().get(player) != null;
            }

            @Override
            public boolean isLocked() {
                return Keksturm.this.isLocked();
            }

            @Override
            public List<KtTeam> getTeams() {
                return getGame().getTeams();
            }

            @Override
            public void setTeam(Player player, KtTeam team) {
                Objects.requireNonNull(getGame().get(player)).setTeam(team);
                teamSelector.update(team);
                scoreboardHandler.setTeam(player, team);
            }
        }, this.variant.getTeamSize());
    }

    public void checkLobbyState() {
        if (!this.isPlayable() || this.game == null) {
            return;
        }
        int players = this.game.getLobbyCount();
        if (this.getGamestate() == Gamestate.IDLE && players >= this.getMinPlayers()) {
            this.startTimer(new LobbyTimer(this, this.config.getLobbyCountdown()));
        } else if (this.getGamestate() == Gamestate.LOBBY && players < this.getMinPlayers()) {
            this.forcedStart = false;
            Bukkit.broadcast(Messages.error(PREFIX, "Der Countdown wurde abgebrochen, da zu wenige Spieler online sind"));
            this.startTimer(new IdleTimer(this));
        }
        // full server: no need to wait
        if (this.timers.current() instanceof LobbyTimer lobbyTimer && players >= this.variant.getSlots()) {
            lobbyTimer.shorten(LobbyTimer.FULL_COUNTDOWN);
        }
    }

    public void forceStart() {
        this.forcedStart = true;
        if (this.timers.current() instanceof LobbyTimer lobbyTimer) {
            lobbyTimer.shorten(LobbyTimer.FULL_COUNTDOWN);
        } else {
            this.startTimer(new LobbyTimer(this, LobbyTimer.FULL_COUNTDOWN));
        }
    }

    // ---------------------------------------------------------------- round

    /**
     * Puts everybody into a team and into their base and starts the round.
     */
    public void startRound() {
        KtGame game = this.getGame();
        game.assignMissingTeams();
        // everybody chose the same team: a round needs at least two teams
        if (game.getLobbyCount() >= 2 && game.getActiveTeams().size() < 2) {
            game.redistribute();
            Bukkit.broadcast(Messages.info(PREFIX, "Alle Spieler waren im selben Team, die Teams wurden neu verteilt"));
        }
        game.createTowers(this.config.getTowerCost(this.variant), this.config.getTowerAreaRadius());

        for (KtPlayer ktPlayer : List.copyOf(game.getPlayers())) {
            Player player = ktPlayer.getPlayer();
            if (player == null) {
                continue;
            }
            KtTeam team = ktPlayer.getTeam();
            if (team == null) {
                this.makeSpectator(player);
                continue;
            }
            player.closeInventory();
            this.prepareForRound(player, team);
            player.sendMessage(Messages.info(PREFIX, "Du spielst in ", team.getDisplayName()));
            CrimxPaper.getInstance().getCosmeticManager().stopActive(player);
            UUID uniqueId = player.getUniqueId();
            Tasks.async(() -> this.statsService.increment(uniqueId, KtStats.GAMES_PLAYED));
        }

        this.npcs.spawn(game);
        this.towerBuilder.spawn(game);
        this.roundStart = System.currentTimeMillis();
        this.gameLoop = new GameLoop(this);
        this.gameLoop.start();
        this.scoreboardHandler.startGame();
        this.startTimer(new InGameTimer(this));
        Titles.send(Bukkit.getServer(), Component.text("Keksturm", CookieItems.COOKIE_COLOR),
                Component.text("Fülle euren Turm als Erstes", NamedTextColor.GRAY), 10, 50, 10);
    }

    /**
     * Start equipment and spawn of a player of a team (round start and rejoin without saved inventory).
     */
    public void prepareForRound(Player player, KtTeam team) {
        this.resetPlayer(player);
        player.setGameMode(org.bukkit.GameMode.SURVIVAL);
        this.upgradeEffects.giveKit(player, team);
        player.teleportAsync(this.getSpawn(team));
        KtPlayer ktPlayer = this.getGame().get(player);
        if (ktPlayer != null) {
            ktPlayer.setSpawnProtection(this.config.getSpawnProtectionMillis());
        }
    }

    /**
     * A player who left during the round is back: same team, saved inventory.
     */
    public void rejoin(Player player, KtPlayer ktPlayer, KtTeam team) {
        ItemStack[] inventory = ktPlayer.takeSavedInventory();
        if (inventory == null) {
            this.prepareForRound(player, team);
        } else {
            this.resetPlayer(player);
            player.setGameMode(org.bukkit.GameMode.SURVIVAL);
            player.getInventory().setContents(inventory);
            this.upgradeEffects.applyItems(player, team);
            player.teleportAsync(this.getSpawn(team));
            ktPlayer.setSpawnProtection(this.config.getSpawnProtectionMillis());
        }
        player.sendMessage(Messages.info(PREFIX, "Willkommen zurück, du spielst weiter in ", team.getDisplayName()));
    }

    public Location getSpawn(KtTeam team) {
        Position spawn = Objects.requireNonNull(team.getConfig().getSpawn());
        return this.getGame().toLocation(spawn);
    }

    /**
     * Kill message and progress; the cookies are dropped by the death listener.
     *
     * @param killer the player who gets the kill, or {@code null}
     */
    public void handleDeath(Player player, @Nullable Player killer) {
        KtPlayer ktPlayer = this.getGame().get(player);
        if (ktPlayer != null) {
            ktPlayer.clearDamage();
            ktPlayer.cancelTeleport();
        }
        if (killer != null && killer != player) {
            Bukkit.broadcast(Messages.info(PREFIX, player.displayName(), " wurde von ", killer.displayName(), " getötet"));
            killer.playSound(killer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
            this.progress.add(killer, ProgressType.KILL, 1);
        } else {
            Bukkit.broadcast(Messages.info(PREFIX, player.displayName(), " ist gestorben"));
        }
    }

    /**
     * Ends the round.
     *
     * @param winner {@code null} for a draw
     */
    public void finish(@Nullable KtTeam winner) {
        if (this.getGamestate() == Gamestate.ENDING) {
            return;
        }
        KtGame game = this.getGame();
        this.stopRoundTasks();
        int winCoins = this.config.getWinCoins();
        int minutes = (int) ((System.currentTimeMillis() - this.roundStart) / 60_000);

        if (winner != null) {
            Bukkit.broadcast(Messages.info(PREFIX, winner.getDisplayName(), " ",
                    Component.text("(", NamedTextColor.DARK_GRAY),
                    Component.join(JoinConfiguration.commas(true), winner.getPlayers().stream()
                            .map(player -> (Component) Component.text(player.getName(), winner.getColor().getTextColor())).toList()),
                    Component.text(")", NamedTextColor.DARK_GRAY), " hat den Turm gefüllt und die Runde gewonnen"));
            for (KtPlayer ktPlayer : winner.getPlayers()) {
                UUID uniqueId = ktPlayer.getUniqueId();
                Tasks.async(() -> {
                    this.statsService.increment(uniqueId, KtStats.GAMES_WON);
                    CrimxAPI.get().coins().add(uniqueId, winCoins);
                });
                Player player = ktPlayer.getPlayer();
                if (player != null) {
                    player.sendMessage(Messages.info(PREFIX, "Du hast gewonnen ", Messages.text("(+" + winCoins + " Coins)", NamedTextColor.GREEN)));
                }
            }
        } else {
            Bukkit.broadcast(Messages.info(PREFIX, "Kein Turm wurde rechtzeitig gefüllt, die Runde endet unentschieden"));
        }
        Bukkit.broadcast(Messages.info(PREFIX, "Rundendauer ", Messages.hl(minutes == 1 ? "eine Minute" : minutes + " Minuten"),
                ", platzierte Maschinen ", Messages.hl(game.getMachines().size())));
        for (KtPlayer ktPlayer : game.getPlayers()) {
            int cookies = ktPlayer.getCollectedCookies();
            UUID uniqueId = ktPlayer.getUniqueId();
            Tasks.async(() -> this.statsService.increment(uniqueId, KtStats.COOKIES_COLLECTED, cookies));
        }

        Component title = winner != null ? winner.getDisplayName() : Component.text("Unentschieden", NamedTextColor.RED);
        Titles.send(Bukkit.getServer(), title, Component.text(winner != null ? "hat das Spiel gewonnen" : "Kein Turm wurde gefüllt",
                NamedTextColor.GRAY), 10, 60, 10);
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.closeInventory();
            this.resetPlayer(player);
            boolean won = winner != null && winner.getMembers().contains(player);
            player.setGameMode(won ? org.bukkit.GameMode.ADVENTURE : org.bukkit.GameMode.SPECTATOR);
            if (won) {
                player.setAllowFlight(true);
            }
            player.playSound(player.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 0.5f);
        }

        this.scoreboardHandler.endGame();
        this.startTimer(new EndingTimer<>(this, Gamestate.ENDING, PREFIX, this.config.getLobbyTask()));
        if (winner != null) {
            this.celebrate(winner);
        }
    }

    private void stopRoundTasks() {
        if (this.gameLoop != null) {
            this.gameLoop.cancel();
            this.gameLoop = null;
        }
        if (this.towerBuilder != null) {
            this.towerBuilder.remove();
        }
        if (this.npcs != null) {
            this.npcs.remove();
        }
        if (this.game != null && this.machineManager != null) {
            this.machineManager.removeLabels(this.game);
        }
    }

    // fireworks above the winners for ten seconds
    private void celebrate(KtTeam winner) {
        FireworkEffect effect = FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE)
                .withColor(winner.getColor().getArmorColor()).withFade(org.bukkit.Color.WHITE).trail(true).build();
        BukkitTask[] task = new BukkitTask[1];
        int[] runs = {0};
        task[0] = Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (runs[0]++ >= 10 || this.getGamestate() != Gamestate.ENDING) {
                task[0].cancel();
                return;
            }
            for (Player player : winner.getMembers()) {
                player.getWorld().spawn(player.getLocation().add(0, 1, 0), Firework.class, firework -> {
                    var meta = firework.getFireworkMeta();
                    meta.addEffect(effect);
                    meta.setPower(1);
                    firework.setFireworkMeta(meta);
                });
            }
        }, 0L, 20L);
        Bukkit.getScheduler().runTaskLater(this, () -> winner.getMembers()
                .forEach(CrimxPaper.getInstance().getCosmeticManager()::playWinAnimation), 20L);
    }

    // ---------------------------------------------------------------- players

    /**
     * Turns a player who joined during a round (or has no team) into a spectator.
     */
    public void makeSpectator(Player player) {
        KtPlayer ktPlayer = this.game != null ? this.game.get(player) : null;
        if (ktPlayer != null) {
            ktPlayer.setSpectator(true);
        }
        this.resetPlayer(player);
        player.setGameMode(org.bukkit.GameMode.SPECTATOR);
        Location spectator = this.getSpectatorSpawn();
        if (spectator != null) {
            player.teleportAsync(spectator);
        }
    }

    public @Nullable Location getSpectatorSpawn() {
        if (this.game == null || this.game.getArena().getSpectator() == null) {
            return null;
        }
        return this.game.toLocation(this.game.getArena().getSpectator());
    }

    public void resetPlayer(Player player) {
        GamePlayers.reset(player);
    }

    /** @return the towers of all active teams, for the scoreboard */
    public List<Tower> getTowers() {
        List<Tower> towers = new ArrayList<>();
        for (KtTeam team : this.getGame().getActiveTeams()) {
            if (team.getTower() != null) {
                towers.add(team.getTower());
            }
        }
        return towers;
    }

    // ---------------------------------------------------------------- state

    public boolean isPlayable() {
        return this.lobbyLoaded && this.game != null;
    }

    /** @return {@code true} while a forced map is loading */
    public boolean isMapLoading() {
        return this.mapLoading;
    }

    public boolean isSetupServer() {
        return this.setupManager != null;
    }

    public int getMinPlayers() {
        return this.forcedStart ? 1 : Math.min(this.variant.getMinPlayers(), this.variant.getSlots());
    }

    /** @return {@code true} once teams and the map can no longer be changed */
    public boolean isLocked() {
        return !this.getGamestate().isLobbyPhase()
                || (this.timers.current() instanceof LobbyTimer lobbyTimer && lobbyTimer.getCountdown() <= LobbyTimer.LOCK_SECONDS);
    }

    /** @return seconds until the round ends as a draw */
    public int getRemainingSeconds() {
        return this.timers.current() instanceof InGameTimer inGameTimer ? inGameTimer.getRemaining() : 0;
    }

    public KtConfig getKtConfig() {
        return this.config;
    }

    public Variant getVariant() {
        return this.variant;
    }

    /** @return the round, {@code null} while the map is loading and on the setup server */
    public @Nullable KtGame getGameOrNull() {
        return this.game;
    }

    /** @return the round; only call where a map is loaded (game listeners, timers after preparing) */
    public KtGame getGame() {
        return Objects.requireNonNull(this.game, "no map loaded");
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

    public @Nullable SetupManager getSetupManager() {
        return this.setupManager;
    }

    public ScoreboardHandler getScoreboardHandler() {
        return this.scoreboardHandler;
    }

    public TeamSelectorGui<KtTeam> getTeamSelector() {
        return this.teamSelector;
    }

    public PartyTeams<KtTeam> getPartyTeams() {
        return this.partyTeams;
    }

    public ForcemapInventory getForcemapInventory() {
        return this.forcemapInventory;
    }

    public NpcManager getNpcs() {
        return this.npcs;
    }

    public TraderGui getTraderGui() {
        return this.traderGui;
    }

    public WitchGui getWitchGui() {
        return this.witchGui;
    }

    public BankerGui getBankerGui() {
        return this.bankerGui;
    }

    public BuilderGui getBuilderGui() {
        return this.builderGui;
    }

    public ProgressTracker getProgress() {
        return this.progress;
    }

    public MachineManager getMachineManager() {
        return this.machineManager;
    }

    public TowerBuilder getTowerBuilder() {
        return this.towerBuilder;
    }

    public UpgradeEffects getUpgradeEffects() {
        return this.upgradeEffects;
    }

    public GoldBlocks getGoldBlocks() {
        return this.goldBlocks;
    }

    public CookieBlocks getCookieBlocks() {
        return this.cookieBlocks;
    }

    public CookieRain getCookieRain() {
        return this.cookieRain;
    }

    public LobbyTips getLobbyTips() {
        return this.lobbyTips;
    }
}
