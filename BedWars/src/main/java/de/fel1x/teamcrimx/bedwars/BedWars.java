package de.fel1x.teamcrimx.bedwars;

import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.bedwars.arena.ArenaConfig;
import de.fel1x.teamcrimx.bedwars.arena.ArenaRepository;
import de.fel1x.teamcrimx.crimxpaper.game.SetupMode;
import de.fel1x.teamcrimx.crimxpaper.game.vote.MapVote;
import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.SlimeMaps;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.bedwars.command.BedWarsCommand;
import de.fel1x.teamcrimx.bedwars.command.StartCommand;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.bedwars.game.GameMode;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.bedwars.inventory.ForcemapInventory;
import de.fel1x.teamcrimx.bedwars.game.ForceResult;
import de.fel1x.teamcrimx.bedwars.listener.BlockListener;
import de.fel1x.teamcrimx.bedwars.listener.BedWarsChatRules;
import de.fel1x.teamcrimx.bedwars.listener.CombatListener;
import de.fel1x.teamcrimx.bedwars.listener.ConnectionListener;
import de.fel1x.teamcrimx.bedwars.listener.InteractListener;
import de.fel1x.teamcrimx.bedwars.listener.ProtectionListener;
import de.fel1x.teamcrimx.bedwars.scoreboard.ScoreboardHandler;
import de.fel1x.teamcrimx.bedwars.setup.SetupListener;
import de.fel1x.teamcrimx.bedwars.setup.SetupManager;
import de.fel1x.teamcrimx.bedwars.shop.Currency;
import de.fel1x.teamcrimx.bedwars.shop.ShopGui;
import de.fel1x.teamcrimx.bedwars.spawner.SpawnerTask;
import de.fel1x.teamcrimx.bedwars.special.InvisibilityListener;
import de.fel1x.teamcrimx.bedwars.special.SpecialItem;
import de.fel1x.teamcrimx.bedwars.special.SpecialItemListener;
import de.fel1x.teamcrimx.bedwars.stats.BedWarsStats;
import de.fel1x.teamcrimx.crimxpaper.game.GamePlayers;
import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatListener;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsRepository;
import de.fel1x.teamcrimx.crimxpaper.game.team.PartyTeams;
import de.fel1x.teamcrimx.crimxpaper.game.team.TeamSelectorGui;
import de.fel1x.teamcrimx.crimxpaper.game.timer.EndingTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimers;
import de.fel1x.teamcrimx.bedwars.timer.IdleTimer;
import de.fel1x.teamcrimx.bedwars.timer.InGameTimer;
import de.fel1x.teamcrimx.bedwars.timer.LobbyTimer;
import de.fel1x.teamcrimx.bedwars.timer.PreparingTimer;
import de.fel1x.teamcrimx.bedwars.timer.SetupTimer;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.game.WaitingLobby;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.FireworkEffect;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.persistence.PersistentDataType;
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
 * Classic BedWars (bronze, iron, gold) on AdvancedSlimePaper.
 * <p>
 * A game server loads one map of its mode read only from the database. A server with
 * {@code setup-server: true} plays no rounds and is used to import and set up maps
 * ({@link SetupManager}).
 */
public final class BedWars extends JavaPlugin implements Listener {

    public static final Component PREFIX = Prefix.BEDWARS;
    public static final String MAP_VOTE_PERMISSION = "bedwars.mapvote";
    /** GridFS bucket and world name prefix of the maps */
    public static final String MAP_BUCKET = "bedwars_maps";
    public static final String WORLD_PREFIX = "bw_";
    /** a player killed by void or fall damage counts as a kill of the last attacker within this time */
    public static final long COMBAT_TAG_MILLIS = 10_000;

    private static BedWars instance;

    private ArenaRepository arenas;
    private SlimeMaps mapWorlds;
    private StatsRepository statsService;
    private WaitingLobby waitingLobby;
    private @Nullable SetupManager setupManager;

    private GameMode mode;
    private @Nullable BedWarsGame game;
    private ScoreboardHandler scoreboardHandler;
    private TeamSelectorGui<BedWarsTeam> teamSelector;
    private ShopGui shopGui;
    private ForcemapInventory forcemapInventory;
    private @Nullable MapVote<ArenaConfig> mapVote;
    private PartyTeams<BedWarsTeam> partyTeams;
    private List<ArenaConfig> maps = List.of();
    private boolean mapLoading;
    private SpawnerTask spawnerTask;
    private NamespacedKey shopKey;
    private final List<Villager> shops = new ArrayList<>();

    private final GameTimers<Gamestate> timers = new GameTimers<>(Gamestate.PREPARING, this::publishServerState);
    private boolean lobbyLoaded;
    private boolean forcedStart;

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

        this.register("bedwars", new BedWarsCommand(this));
        this.register("start", new StartCommand(this));
        this.register("stats", BedWarsStats.createCommand(this));

        // setup server: by config or started by an admin with /setupserver in the lobby
        if (this.getConfig().getBoolean("setup-server", false) || SetupMode.isRequested()) {
            this.setupManager = new SetupManager(this);
            Bukkit.getPluginManager().registerEvents(new SetupListener(this, this.setupManager), this);
            this.startTimer(new SetupTimer(this));
            this.getLogger().info("Running as setup server - no rounds are played");
            return;
        }

        // team prefixes replace the rank name tags on this server
        CrimxPaper.getInstance().getRankService().setNameTagsEnabled(false);
        this.lobbyLoaded = this.waitingLobby.load();
        this.mode = this.chooseMode();
        this.getLogger().info("Mode: " + this.mode.getName());

        Bukkit.getPluginManager().registerEvents(this, this);
        this.startTimer(new PreparingTimer(this));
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
        if (this.spawnerTask != null) {
            this.spawnerTask.stop();
        }
        if (this.scoreboardHandler != null) {
            this.scoreboardHandler.closeAll();
        }
        if (this.setupManager != null) {
            this.setupManager.closeAll();
        }
    }

    private void register(String name, TabExecutor executor) {
        Objects.requireNonNull(this.getCommand(name), name).setExecutor(executor);
        Objects.requireNonNull(this.getCommand(name), name).setTabCompleter(executor);
    }

    /**
     * The lobby requests a mode with the start property "mode"; otherwise the configured default is used.
     */
    private GameMode chooseMode() {
        Object requested = CrimxAPI.get().network().getStartProperties().get("mode");
        GameMode mode = GameMode.byName(requested != null ? requested.toString() : null);
        if (mode == null) {
            mode = GameMode.byName(this.getConfig().getString("default-mode", "4x2"));
        }
        return mode != null ? mode : GameMode.MODE_4x2;
    }

    // ---------------------------------------------------------------- map

    private record LoadedMap(ArenaConfig arena, SlimeWorld world, List<ArenaConfig> maps) {
    }

    /**
     * Picks a random map of the mode and loads it read only from the database. A start property
     * "map" forces a map.
     */
    private void loadMap() {
        Object forced = CrimxAPI.get().network().getStartProperties().get("map");
        CrimxAPI.get().async(() -> {
            List<ArenaConfig> all = this.arenas.findPlayable(this.mode);
            List<ArenaConfig> playable = all;
            if (forced != null) {
                playable = playable.stream().filter(arena -> arena.getName().equalsIgnoreCase(forced.toString())).toList();
            }
            if (playable.isEmpty()) {
                throw new IllegalStateException("No playable map for mode " + this.mode.getName());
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
            this.game = new BedWarsGame(loaded.arena(), world);
            this.scoreboardHandler = new ScoreboardHandler(this, this.game);
            this.teamSelector = this.createTeamSelector();
            this.shopGui = new ShopGui();
            this.maps = loaded.maps();
            this.forcemapInventory = new ForcemapInventory(this, this.maps);
            // a map requested by the lobby is not voted on
            List<ArenaConfig> options = forced == null ? MapVote.candidates(loaded.arena(), loaded.maps(),
                    this.getConfig().getInt("map-vote.options", 5)) : null;
            this.mapVote = options != null ? new MapVote<>(PREFIX, MAP_VOTE_PERMISSION, options, ArenaConfig::getName, ArenaConfig::getBuilder) : null;
            this.partyTeams = this.createPartyTeams();
            this.registerGameListeners();
            this.getLogger().info("Map " + loaded.arena().getName() + " loaded");
            this.startTimer(new IdleTimer(this));
        }));
    }

    /**
     * Loads another map of the same mode before the round. The waiting players are in the lobby
     * world, so the map can simply be swapped; teams keep their players.
     */
    public ForceResult forceMap(ArenaConfig map) {
        BedWarsGame game = Objects.requireNonNull(this.game);
        if (this.isLocked() || (this.timers.current() instanceof LobbyTimer lobbyTimer && lobbyTimer.getCountdown() <= LobbyTimer.FULL_COUNTDOWN)) {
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
        BedWarsGame game = Objects.requireNonNull(this.game);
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
        world.setGameRule(GameRules.KEEP_INVENTORY, false);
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
        Bukkit.getPluginManager().registerEvents(new InvisibilityListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GameChatListener(new BedWarsChatRules(this)), this);
    }

    // ---------------------------------------------------------------- cloud

    /**
     * Tells the network whether players can be sent here: only while the server waits for players.
     * The lobby reads "mode" to find servers for its quick join.
     */
    public void publishServerState() {
        if (this.setupManager != null) {
            CrimxAPI.get().network().publishServerState("Setup", 20, false, Map.of("mode", "setup"));
            return;
        }
        boolean joinable = this.isPlayable() && this.getGamestate().isLobbyPhase();
        String map = this.game != null ? this.game.getArena().getName() : "Lädt";
        int slots = this.mode.getSlots();
        Bukkit.motd(Component.text(map));
        CrimxAPI.get().network().publishServerState(map + " " + this.mode.getName(), joinable ? slots : slots + 20, joinable,
                Map.of("mode", this.mode.getName(), "map", map));
    }

    // ---------------------------------------------------------------- game flow

    public void startTimer(GameTimer<?, Gamestate> next) {
        this.timers.start(next);
    }

    public @Nullable GameTimer<?, Gamestate> getTimer() {
        return this.timers.current();
    }

    private TeamSelectorGui<BedWarsTeam> createTeamSelector() {
        return new TeamSelectorGui<>(PREFIX, new TeamSelectorGui.Handler<>() {
            @Override
            public @Nullable BedWarsTeam getTeam(Player player) {
                BedWarsPlayer bedWarsPlayer = getGame().get(player);
                return bedWarsPlayer != null ? bedWarsPlayer.getTeam() : null;
            }

            @Override
            public boolean isKnown(Player player) {
                return getGame().get(player) != null;
            }

            @Override
            public boolean isLocked() {
                return BedWars.this.isLocked();
            }

            @Override
            public void setTeam(Player player, BedWarsTeam team) {
                Objects.requireNonNull(getGame().get(player)).setTeam(team);
                scoreboardHandler.setTeam(player, team);
            }
        }, this.getGame().getTeams());
    }

    // the game is replaced by a forcemap, so every call asks for the current one
    private PartyTeams<BedWarsTeam> createPartyTeams() {
        return new PartyTeams<>(new PartyTeams.Handler<>() {
            @Override
            public @Nullable BedWarsTeam getTeam(Player player) {
                BedWarsPlayer bedWarsPlayer = getGame().get(player);
                return bedWarsPlayer != null ? bedWarsPlayer.getTeam() : null;
            }

            @Override
            public boolean isKnown(Player player) {
                return getGame().get(player) != null;
            }

            @Override
            public boolean isLocked() {
                return BedWars.this.isLocked();
            }

            @Override
            public List<BedWarsTeam> getTeams() {
                return getGame().getTeams();
            }

            @Override
            public void setTeam(Player player, BedWarsTeam team) {
                Objects.requireNonNull(getGame().get(player)).setTeam(team);
                teamSelector.update(team);
                scoreboardHandler.setTeam(player, team);
            }
        }, this.mode.getTeamSize());
    }

    public Gamestate getGamestate() {
        return this.timers.state();
    }

    public void checkLobbyState() {
        if (!this.isPlayable() || this.game == null) {
            return;
        }
        int players = this.game.getLobbyPlayers().size();
        if (this.getGamestate() == Gamestate.IDLE && players >= this.getMinPlayers()) {
            this.startTimer(new LobbyTimer(this, this.getConfig().getInt("lobby-countdown", 60)));
        } else if (this.getGamestate() == Gamestate.LOBBY && players < this.getMinPlayers()) {
            this.forcedStart = false;
            Bukkit.broadcast(Messages.error(PREFIX, "Der Countdown wurde abgebrochen, da zu wenige Spieler online sind"));
            this.startTimer(new IdleTimer(this));
        }
        // full server: no need to wait
        if (this.timers.current() instanceof LobbyTimer lobbyTimer && players >= this.mode.getSlots()) {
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

    /**
     * Puts everybody into a team and onto their island.
     */
    public void startRound() {
        BedWarsGame game = Objects.requireNonNull(this.game);
        game.assignMissingTeams();
        // everybody chose the same team: a round needs at least two teams
        if (game.getLobbyPlayers().size() >= 2 && game.getTeams().stream().filter(team -> !team.getMembers().isEmpty()).count() < 2) {
            game.redistribute();
            Bukkit.broadcast(Messages.info(PREFIX, "Alle Spieler waren im selben Team, die Teams wurden neu verteilt"));
        }

        // islands without players have no bed - nobody has to rush them
        for (BedWarsTeam team : game.getTeams()) {
            if (team.getMembers().isEmpty()) {
                team.setEliminated(true);
                this.removeBed(team);
            }
        }

        for (Player player : List.copyOf(game.getLobbyPlayers())) {
            BedWarsPlayer bedWarsPlayer = game.get(player);
            if (bedWarsPlayer == null || bedWarsPlayer.getTeam() == null) {
                this.makeSpectator(player);
                continue;
            }
            BedWarsTeam team = bedWarsPlayer.getTeam();
            player.closeInventory();
            this.resetPlayer(player);
            player.setGameMode(org.bukkit.GameMode.SURVIVAL);
            player.teleportAsync(game.toLocation(Objects.requireNonNull(team.getConfig().getSpawn())));
            bedWarsPlayer.setSpawnProtection(this.getSpawnProtectionMillis());
            player.sendMessage(Messages.info(PREFIX, "Du spielst in ", team.getDisplayName()));
            CrimxPaper.getInstance().getCosmeticManager().stopActive(player);
            UUID uniqueId = player.getUniqueId();
            Tasks.async(() -> this.statsService.increment(uniqueId, BedWarsStats.GAMES_PLAYED));
        }
        game.getLobbyPlayers().clear();

        this.spawnShops(game);
        this.spawnerTask = new SpawnerTask(game);
        this.spawnerTask.start(this);
        this.scoreboardHandler.startGame();
        this.startTimer(new InGameTimer(this));
        Titles.send(Bukkit.getServer(), Component.text("BedWars", NamedTextColor.RED),
                Component.text("Zerstöre die Betten der anderen Teams", NamedTextColor.GRAY), 10, 50, 10);
    }

    private void spawnShops(BedWarsGame game) {
        for (BedWarsTeam team : game.getTeams()) {
            Position position = team.getConfig().getShop();
            if (position == null || team.isEliminated()) {
                continue;
            }
            Villager villager = game.getWorld().spawn(game.toLocation(position), Villager.class, entity -> {
                entity.setAI(false);
                entity.setInvulnerable(true);
                entity.setSilent(true);
                entity.setCollidable(false);
                entity.setPersistent(false);
                entity.customName(Component.text("Shop", NamedTextColor.GOLD));
                entity.setCustomNameVisible(true);
                entity.getPersistentDataContainer().set(this.shopKey, PersistentDataType.BYTE, (byte) 1);
            });
            this.shops.add(villager);
        }
    }

    public boolean isShop(org.bukkit.entity.Entity entity) {
        return entity instanceof Villager && entity.getPersistentDataContainer().has(this.shopKey);
    }

    // ---------------------------------------------------------------- beds and deaths

    /**
     * An enemy broke the bed of a team.
     */
    public void destroyBed(BedWarsTeam team, Player destroyer) {
        BedWarsGame game = Objects.requireNonNull(this.game);
        team.setBedAlive(false);
        this.removeBed(team);

        Bukkit.getServer().playSound(net.kyori.adventure.sound.Sound.sound(Sound.ENTITY_ENDER_DRAGON_GROWL,
                net.kyori.adventure.sound.Sound.Source.MASTER, 1f, 1f));
        Bukkit.broadcast(Messages.info(PREFIX, "Das Bett von ", team.getDisplayName(), " wurde von ", destroyer.displayName(), " zerstört"));
        for (Player member : team.getMembers()) {
            Titles.send(member, Component.text("Bett zerstört", NamedTextColor.RED),
                    Component.text("Du kannst nicht mehr respawnen", NamedTextColor.GRAY), 5, 50, 10);
        }
        UUID uniqueId = destroyer.getUniqueId();
        Tasks.async(() -> this.statsService.increment(uniqueId, BedWarsStats.BEDS_DESTROYED));
        this.scoreboardHandler.updateTeams();

        // a team whose last players already died is gone now
        if (game.getAliveMembers(team) == 0) {
            this.eliminateIfEmpty(team);
        }
    }

    /** Removes the bed blocks without drops */
    public void removeBed(BedWarsTeam team) {
        BedWarsGame game = Objects.requireNonNull(this.game);
        for (BlockPos pos : new BlockPos[]{team.getConfig().getBedHead(), team.getConfig().getBedFoot()}) {
            if (pos != null) {
                pos.toBlock(game.getWorld()).setType(Material.AIR, false);
            }
        }
    }

    /**
     * Handles the death of a player: kill message, stats and elimination if the bed is gone.
     *
     * @param killer the player who gets the kill, or {@code null}
     */
    public void handleDeath(Player player, @Nullable Player killer) {
        BedWarsGame game = Objects.requireNonNull(this.game);
        BedWarsPlayer bedWarsPlayer = game.get(player);
        if (bedWarsPlayer == null || bedWarsPlayer.getTeam() == null || !bedWarsPlayer.isAlive()) {
            return;
        }
        BedWarsTeam team = bedWarsPlayer.getTeam();
        bedWarsPlayer.clearDamage();

        if (killer != null && killer != player) {
            Bukkit.broadcast(Messages.info(PREFIX, player.displayName(), " wurde von ", killer.displayName(), " getötet"));
            BedWarsPlayer killerPlayer = game.get(killer);
            if (killerPlayer != null) {
                killerPlayer.addRoundKill();
            }
            killer.playSound(killer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
            UUID killerId = killer.getUniqueId();
            Tasks.async(() -> this.statsService.increment(killerId, BedWarsStats.KILLS));
        } else {
            Bukkit.broadcast(Messages.info(PREFIX, player.displayName(), " ist gestorben"));
        }
        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> this.statsService.increment(uniqueId, BedWarsStats.DEATHS));

        if (!team.isBedAlive()) {
            bedWarsPlayer.setAlive(false);
            player.sendMessage(Messages.error(PREFIX, "Du bist ausgeschieden"));
            this.scoreboardHandler.setTeam(player, null);
            this.eliminateIfEmpty(team);
        }
        this.scoreboardHandler.updateTeams();
    }

    /**
     * Removes a team from the round once none of its players is alive any more.
     */
    public void eliminateIfEmpty(BedWarsTeam team) {
        BedWarsGame game = Objects.requireNonNull(this.game);
        if (team.isEliminated() || game.getAliveMembers(team) > 0) {
            return;
        }
        team.setEliminated(true);
        if (team.isBedAlive()) {
            team.setBedAlive(false);
            this.removeBed(team);
        }
        Bukkit.broadcast(Messages.info(PREFIX, team.getDisplayName(), " wurde ausgelöscht"));
        this.scoreboardHandler.updateTeams();
        this.checkWin();
    }

    public void checkWin() {
        if (this.getGamestate() != Gamestate.INGAME || this.game == null) {
            return;
        }
        List<BedWarsTeam> alive = this.game.getAliveTeams();
        if (alive.size() <= 1) {
            this.finish(alive.isEmpty() ? null : alive.getFirst());
        }
    }

    public void finish(@Nullable BedWarsTeam winner) {
        if (this.getGamestate() == Gamestate.ENDING) {
            return;
        }
        int winCoins = this.getConfig().getInt("coins.win", 100);
        if (this.spawnerTask != null) {
            this.spawnerTask.stop();
        }

        if (winner != null) {
            Bukkit.broadcast(Messages.info(PREFIX, winner.getDisplayName(), " ",
                    Component.text("(", NamedTextColor.DARK_GRAY),
                    Component.join(JoinConfiguration.commas(true), winner.getMembers().stream().map(Player::displayName).toList()),
                    Component.text(")", NamedTextColor.DARK_GRAY), " hat die Runde gewonnen"));
            for (Player player : winner.getMembers()) {
                if (!player.isOnline()) {
                    continue;
                }
                UUID uniqueId = player.getUniqueId();
                Tasks.async(() -> {
                    this.statsService.increment(uniqueId, BedWarsStats.GAMES_WON);
                    CrimxAPI.get().coins().add(uniqueId, winCoins);
                });
                player.sendMessage(Messages.info(PREFIX, "Du hast gewonnen ", Messages.text("(+" + winCoins + " Coins)", NamedTextColor.GREEN)));
            }
        } else {
            Bukkit.broadcast(Messages.info(PREFIX, "Die Runde endet unentschieden"));
        }

        Component title = winner != null ? winner.getDisplayName() : Component.text("Niemand", NamedTextColor.RED);
        Titles.send(Bukkit.getServer(), title, Component.text("hat das Spiel gewonnen", NamedTextColor.GRAY), 10, 60, 10);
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
        this.startTimer(new EndingTimer<>(this, Gamestate.ENDING, PREFIX, this.getConfig().getString("lobby-task", "Lobby")));
        if (winner != null) {
            this.celebrate(winner);
        }
    }

    // fireworks above the winners for ten seconds
    private void celebrate(BedWarsTeam winner) {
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
                if (player.isOnline()) {
                    player.getWorld().spawn(player.getLocation().add(0, 1, 0), Firework.class, firework -> {
                        var meta = firework.getFireworkMeta();
                        meta.addEffect(effect);
                        meta.setPower(1);
                        firework.setFireworkMeta(meta);
                    });
                }
            }
        }, 0L, 20L);
        Bukkit.getScheduler().runTaskLater(this, () -> winner.getMembers().stream().filter(Player::isOnline)
                .forEach(CrimxPaper.getInstance().getCosmeticManager()::playWinAnimation), 20L);
    }

    // ---------------------------------------------------------------- players

    /**
     * Turns a player who joined during a round (or was eliminated) into a spectator.
     */
    public void makeSpectator(Player player) {
        if (this.game != null) {
            this.game.getLobbyPlayers().remove(player);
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
        return this.forcedStart ? 2 : Math.min(this.mode.getMinPlayers(), this.mode.getSlots());
    }

    /** @return {@code true} once teams can no longer be changed */
    public boolean isLocked() {
        return !this.getGamestate().isLobbyPhase()
                || (this.timers.current() instanceof LobbyTimer lobbyTimer && lobbyTimer.getCountdown() <= LobbyTimer.LOCK_SECONDS);
    }

    public long getSpawnProtectionMillis() {
        return this.getConfig().getLong("spawn-protection-seconds", 2) * 1000;
    }

    public int getRoundSeconds() {
        return this.timers.current() instanceof InGameTimer inGameTimer ? inGameTimer.getSeconds() : 0;
    }

    public GameMode getMode() {
        return this.mode;
    }

    /** @return the round, {@code null} while the map is loading and on the setup server */
    public @Nullable BedWarsGame getGameOrNull() {
        return this.game;
    }

    /** @return the round; only call where a map is loaded (game listeners, timers after preparing) */
    public BedWarsGame getGame() {
        return Objects.requireNonNull(this.game, "no map loaded");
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

    public @Nullable SetupManager getSetupManager() {
        return this.setupManager;
    }

    public ScoreboardHandler getScoreboardHandler() {
        return this.scoreboardHandler;
    }

    public TeamSelectorGui<BedWarsTeam> getTeamSelector() {
        return this.teamSelector;
    }

    public ForcemapInventory getForcemapInventory() {
        return this.forcemapInventory;
    }

    public PartyTeams<BedWarsTeam> getPartyTeams() {
        return this.partyTeams;
    }

    public ShopGui getShopGui() {
        return this.shopGui;
    }
}
