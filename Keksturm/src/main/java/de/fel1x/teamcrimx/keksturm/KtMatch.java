package de.fel1x.teamcrimx.keksturm;

import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.match.MatchRole;
import de.fel1x.teamcrimx.crimxapi.match.MatchState;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.game.TestRound;
import de.fel1x.teamcrimx.crimxpaper.game.GamePlayers;
import de.fel1x.teamcrimx.crimxpaper.game.match.GameMatch;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchContext;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchEndingTimer;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchLobbies;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsRepository;
import de.fel1x.teamcrimx.crimxpaper.game.team.PartyTeams;
import de.fel1x.teamcrimx.crimxpaper.game.team.TeamSelectorGui;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimers;
import de.fel1x.teamcrimx.crimxpaper.game.vote.MapVote;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.keksturm.arena.ArenaConfig;
import de.fel1x.teamcrimx.keksturm.arena.MachineStructures;
import de.fel1x.teamcrimx.keksturm.arena.Variant;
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
import de.fel1x.teamcrimx.keksturm.listener.LobbyItems;
import de.fel1x.teamcrimx.keksturm.machine.MachineManager;
import de.fel1x.teamcrimx.keksturm.scoreboard.ScoreboardHandler;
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
import de.fel1x.teamcrimx.keksturm.tower.Tower;
import de.fel1x.teamcrimx.keksturm.tower.TowerBuilder;
import de.fel1x.teamcrimx.keksturm.upgrade.UpgradeEffects;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;

/**
 * One Keksturm round. The server runs several of them at once; each has its own waiting lobby (a
 * copy of the lobby world), its own copy of the map, teams with account and upgrades, tower,
 * machines, shops, game loop, timers and scoreboards.
 * <p>
 * The variant comes from the match ({@code variant} property of the quick join variant), a
 * {@code map} property forces a map and switches the map vote off.
 */
public final class KtMatch extends GameMatch {

    private static final Sound ROUND_END_SOUND = Sound.sound(org.bukkit.Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, Sound.Source.MASTER, 1f, 0.5f);
    private static final Sound KILL_SOUND = Sound.sound(org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, Sound.Source.PLAYER, 1f, 1f);

    private final Keksturm plugin;
    private final KtConfig config;
    private final Variant variant;
    private final @Nullable String forcedMap;

    private @Nullable KtGame game;
    private MatchLobbies.@Nullable MatchLobby lobby;
    private ScoreboardHandler scoreboardHandler;
    private TeamSelectorGui<KtTeam> teamSelector;
    private PartyTeams<KtTeam> partyTeams;
    private ForcemapInventory forcemapInventory;
    private @Nullable MapVote<ArenaConfig> mapVote;
    private boolean mapLoading;
    private int mapCopies;

    private final NpcManager npcs;
    private final TraderGui traderGui;
    private final WitchGui witchGui;
    private final BankerGui bankerGui;
    private final BuilderGui builderGui;
    private final ProgressTracker progress;
    private final MachineManager machineManager;
    private final TowerBuilder towerBuilder;
    private final UpgradeEffects upgradeEffects;
    private final GoldBlocks goldBlocks;
    private final CookieBlocks cookieBlocks;
    private final CookieRain cookieRain;
    private final LobbyTips lobbyTips;
    private @Nullable GameLoop gameLoop;
    private long roundStart;

    private final GameTimers<Gamestate> timers = new GameTimers<>(Gamestate.PREPARING, this::syncState);
    private boolean forcedStart;
    /** started with /start test or as test round from the lobby */
    private boolean testRound;

    public KtMatch(Keksturm plugin, MatchContext context) {
        super(context);
        this.plugin = plugin;
        this.config = plugin.getKtConfig();
        Variant requested = Variant.byName(context.spec().stringProperty("variant"));
        this.variant = requested != null ? requested : plugin.getDefaultVariant();
        this.forcedMap = context.spec().stringProperty("map");

        // everything of a round belongs to the match, nothing is shared with other matches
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
    }

    // ---------------------------------------------------------------- loading

    private record LoadedMap(ArenaConfig arena, SlimeWorld world, List<ArenaConfig> maps) {
    }

    @Override
    protected CompletableFuture<Void> load() {
        this.startTimer(new PreparingTimer(this));
        CompletableFuture<Void> lobbyLoaded = this.plugin.getLobbies().create(this).thenAccept(lobby -> this.lobby = lobby);
        CompletableFuture<Void> mapLoaded = new CompletableFuture<>();
        CrimxAPI.get().async(() -> {
            List<ArenaConfig> all = this.plugin.getArenas().findPlayable(this.variant);
            List<ArenaConfig> playable = all;
            if (this.forcedMap != null) {
                playable = playable.stream().filter(arena -> arena.getName().equalsIgnoreCase(this.forcedMap)).toList();
            }
            if (playable.isEmpty()) {
                throw new IllegalStateException("No playable map for variant " + this.variant.getName());
            }
            ArenaConfig arena = playable.get(ThreadLocalRandom.current().nextInt(playable.size()));
            return new LoadedMap(arena, this.plugin.readMap(arena.getName()), all);
        }).whenComplete((loaded, throwable) -> Tasks.sync(() -> {
            if (throwable != null) {
                mapLoaded.completeExceptionally(throwable);
                return;
            }
            if (this.isClosed()) {
                mapLoaded.completeExceptionally(new IllegalStateException("closed while loading"));
                return;
            }
            World world = this.loadMapWorld(loaded.world());
            this.game = new KtGame(loaded.arena(), world);
            this.scoreboardHandler = new ScoreboardHandler(this, this.game);
            this.teamSelector = this.createTeamSelector();
            this.partyTeams = this.createPartyTeams();
            this.forcemapInventory = new ForcemapInventory(this, loaded.maps());
            // a map requested by the lobby is not voted on
            List<ArenaConfig> options = this.forcedMap == null ? MapVote.candidates(loaded.arena(), loaded.maps(),
                    this.plugin.getConfig().getInt("map-vote.options", 5)) : null;
            this.mapVote = options != null ? new MapVote<>(Keksturm.PREFIX, Keksturm.MAP_VOTE_PERMISSION, options,
                    ArenaConfig::getName, ArenaConfig::getBuilder, this.audience()) : null;
            mapLoaded.complete(null);
        }));
        // both parts complete on the main thread, so this runs there - before the manager lets players in
        return CompletableFuture.allOf(lobbyLoaded, mapLoaded).thenRun(() -> {
            if (!this.isClosed()) {
                this.getLogger().info(this.id() + ": map " + this.getGame().getArena().getName() + " (" + this.variant.getName() + ") loaded");
                this.startTimer(new IdleTimer(this));
            }
        });
    }

    private World loadMapWorld(SlimeWorld template) {
        String suffix = this.mapCopies++ == 0 ? "map" : "map" + this.mapCopies;
        World world = this.plugin.getMapWorlds().loadCopy(template, MatchLobbies.worldName(this, suffix));
        Keksturm.prepareWorld(world);
        this.addWorld(world);
        return world;
    }

    // ---------------------------------------------------------------- match hooks

    @Override
    protected void onJoin(Player player, MatchRole role, boolean rejoin) {
        KtGame game = this.getGame();
        KtPlayer known = game.get(player);
        KtPlayer ktPlayer = game.join(player);
        ktPlayer.setPresent(true);
        if (!ktPlayer.isLoaded()) {
            UUID uniqueId = player.getUniqueId();
            String name = player.getName();
            Tasks.async(() -> this.plugin.getStatsService().load(uniqueId, name), ktPlayer::setStats);
        }
        this.scoreboardHandler.handleJoin(player);

        if (role == MatchRole.PLAY && this.getGamestate().isLobbyPhase()) {
            ktPlayer.setSpectator(false);
            this.resetPlayer(player);
            player.setGameMode(org.bukkit.GameMode.ADVENTURE);
            player.getInventory().setItem(LobbyItems.SLOT_TEAMS, LobbyItems.TEAMS);
            player.getInventory().setItem(LobbyItems.SLOT_PARTICLES, LobbyItems.PARTICLES);
            player.getInventory().setItem(LobbyItems.SLOT_LEAVE, LobbyItems.LEAVE);
            if (player.hasPermission(ForcemapInventory.PERMISSION)) {
                player.getInventory().setItem(LobbyItems.SLOT_FORCEMAP, LobbyItems.FORCEMAP);
            }
            if (this.mapVote != null && this.mapVote.isOpen() && player.hasPermission(Keksturm.MAP_VOTE_PERMISSION)) {
                player.getInventory().setItem(LobbyItems.SLOT_MAP_VOTE, MapVote.HOTBAR_ITEM);
            }
            player.teleport(this.getLobbySpawn());
            this.broadcast(GamePlayers.joinMessage(player));
            this.scoreboardHandler.updatePlayers();
            this.checkLobbyState();
            this.partyTeams.handleJoin(player);
            return;
        }

        // a player of a team is back
        KtTeam team = rejoin && known != null && !known.isSpectator() ? known.getTeam() : null;
        if (this.getGamestate() == Gamestate.INGAME && team != null) {
            this.broadcast(GamePlayers.joinMessage(player));
            this.rejoin(player, ktPlayer, team);
            this.scoreboardHandler.setTeam(player, team);
            return;
        }
        this.makeSpectator(player);
    }

    @Override
    protected boolean canRejoin(UUID uniqueId) {
        if (this.game == null || this.getGamestate() != Gamestate.INGAME) {
            return false;
        }
        KtPlayer ktPlayer = this.game.get(uniqueId);
        return ktPlayer != null && !ktPlayer.isSpectator() && ktPlayer.getTeam() != null;
    }

    @Override
    protected void onQuit(Player player) {
        KtGame game = this.getGame();
        KtPlayer ktPlayer = game.get(player);
        KtTeam team = game.getTeam(player);

        if (this.getGamestate().isLobbyPhase() || team != null) {
            this.broadcast(GamePlayers.quitMessage(player));
        }
        this.scoreboardHandler.handleQuit(player);
        if (this.mapVote != null) {
            this.mapVote.remove(player.getUniqueId());
        }
        this.removeGuis(player);

        if (this.getGamestate().isLobbyPhase()) {
            // the team slot is free again
            KtTeam chosen = ktPlayer != null ? ktPlayer.getTeam() : null;
            game.remove(player);
            if (chosen != null) {
                this.teamSelector.update(chosen);
            }
            this.scoreboardHandler.updatePlayers();
            this.checkLobbyState();
            return;
        }

        if (ktPlayer == null) {
            return;
        }
        if (this.getGamestate() == Gamestate.INGAME && team != null) {
            // stays in the team and continues with this inventory after a rejoin
            ktPlayer.cancelTeleport();
            ktPlayer.saveInventory(player);
        }
        ktPlayer.setPresent(false);
        if (this.getGamestate() == Gamestate.INGAME && team != null && team.isAbandoned()) {
            this.broadcast(Messages.info(Keksturm.PREFIX, "Alle Spieler aus ", team.getDisplayName(),
                    " haben die Runde verlassen, ihre Maschinen produzieren nur noch die Hälfte"));
        }
    }

    @Override
    protected void onClose() {
        this.timers.stop();
        this.stopRoundTasks();
        if (this.scoreboardHandler != null) {
            this.scoreboardHandler.closeAll();
        }
        if (this.mapVote != null) {
            this.mapVote.cancel();
        }
        if (this.lobby != null) {
            this.lobby.close();
        }
        for (Player player : this.members()) {
            this.removeGuis(player);
        }
    }

    // the shop GUIs are cached per player while the player is in the match
    private void removeGuis(Player player) {
        this.traderGui.remove(player);
        this.witchGui.remove(player);
        this.bankerGui.remove(player);
        this.builderGui.remove(player);
    }

    @Override
    public int maxPlayers() {
        return this.variant.getSlots();
    }

    @Override
    public @Nullable String mapName() {
        return this.game != null ? this.game.getArena().getName() : null;
    }

    @Override
    public String motd() {
        return (this.game != null ? this.game.getArena().getName() : "Lädt") + " " + this.variant.getName();
    }

    @Override
    public Map<String, Object> properties() {
        return Map.of("variant", this.variant.getName());
    }

    // ---------------------------------------------------------------- map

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
        CrimxAPI.get().async(() -> this.plugin.readMap(map.getName())).whenComplete((slimeWorld, throwable) -> Tasks.sync(() -> {
            this.mapLoading = false;
            if (this.isClosed()) {
                return;
            }
            if (throwable != null) {
                this.getLogger().log(java.util.logging.Level.SEVERE, "Forced map " + map.getName() + " could not be loaded", throwable);
                this.broadcast(Messages.error(Keksturm.PREFIX, "Die Map ", Messages.hl(map.getName()), " konnte nicht geladen werden"));
                return;
            }
            if (!this.getGamestate().isLobbyPhase()) {
                return;
            }
            World old = game.getWorld();
            World world = this.loadMapWorld(slimeWorld);
            game.changeMap(map, world);
            this.removeWorld(old);
            this.scoreboardHandler.updateMap();
            this.changed();
            if (announce) {
                this.broadcast(Messages.info(Keksturm.PREFIX, "Die Map wurde zu ", Messages.hl(map.getName()),
                        Messages.text(" (von " + map.getBuilder() + ")", NamedTextColor.DARK_GRAY), " geändert"));
            }
        }));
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

    // the network sees the state of the match
    private void syncState() {
        this.setState(switch (this.timers.state()) {
            case PREPARING, SETUP -> MatchState.LOADING;
            case IDLE, LOBBY -> MatchState.WAITING;
            case INGAME -> MatchState.RUNNING;
            case ENDING -> MatchState.ENDING;
        });
    }

    private TeamSelectorGui<KtTeam> createTeamSelector() {
        return new TeamSelectorGui<>(Keksturm.PREFIX, new TeamSelectorGui.Handler<>() {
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
                return KtMatch.this.isLocked();
            }

            @Override
            public void setTeam(Player player, KtTeam team) {
                Objects.requireNonNull(getGame().get(player)).setTeam(team);
                scoreboardHandler.setTeam(player, team);
            }
        }, this.getGame().getTeams());
    }

    // the game is replaced by a forcemap, so every call asks for the current one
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
                return KtMatch.this.isLocked();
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
        if (!this.isPlayable()) {
            return;
        }
        int players = this.getGame().getLobbyCount();
        // test round from the lobby: starts as soon as the admin is there
        if (players > 0 && !this.forcedStart && this.getGamestate().isLobbyPhase() && TestRound.isRequested(this.properties())) {
            this.forceStart(true);
        }
        if (this.getGamestate() == Gamestate.IDLE && players >= this.getMinPlayers()) {
            this.startTimer(new LobbyTimer(this, this.config.getLobbyCountdown()));
        } else if (this.getGamestate() == Gamestate.LOBBY && players < this.getMinPlayers()) {
            this.forcedStart = false;
            this.testRound = false;
            this.broadcast(Messages.error(Keksturm.PREFIX, "Der Countdown wurde abgebrochen, da zu wenige Spieler online sind"));
            this.startTimer(new IdleTimer(this));
        }
        // full round: no need to wait
        if (this.timers.current() instanceof LobbyTimer lobbyTimer && players >= this.variant.getSlots()) {
            lobbyTimer.shorten(LobbyTimer.FULL_COUNTDOWN);
        }
    }

    public void forceStart() {
        this.forceStart(false);
    }

    /**
     * Shortens the countdown; a forced round needs a single player. The round only ends with the
     * tower or the time, so a test round needs nothing else.
     *
     * @param test test round (started with /start test or from the lobby)
     */
    public void forceStart(boolean test) {
        this.forcedStart = true;
        this.testRound |= test;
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
            this.broadcast(Messages.info(Keksturm.PREFIX, "Alle Spieler waren im selben Team, die Teams wurden neu verteilt"));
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
            player.sendMessage(Messages.info(Keksturm.PREFIX, "Du spielst in ", team.getDisplayName()));
            CrimxPaper.getInstance().getCosmeticManager().stopActive(player);
            UUID uniqueId = player.getUniqueId();
            Tasks.async(() -> this.plugin.getStatsService().increment(uniqueId, KtStats.GAMES_PLAYED));
        }

        this.npcs.spawn(game);
        this.towerBuilder.spawn(game);
        this.roundStart = System.currentTimeMillis();
        this.gameLoop = new GameLoop(this);
        this.gameLoop.start();
        this.scoreboardHandler.startGame();
        this.startTimer(new InGameTimer(this));
        Titles.send(this.audience(), Component.text("Keksturm", CookieItems.COOKIE_COLOR),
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
        player.sendMessage(Messages.info(Keksturm.PREFIX, "Willkommen zurück, du spielst weiter in ", team.getDisplayName()));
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
        if (killer != null && killer != player && this.contains(killer)) {
            this.broadcast(Messages.info(Keksturm.PREFIX, player.displayName(), " wurde von ", killer.displayName(), " getötet"));
            killer.playSound(KILL_SOUND, Sound.Emitter.self());
            this.progress.add(killer, ProgressType.KILL, 1);
        } else {
            this.broadcast(Messages.info(Keksturm.PREFIX, player.displayName(), " ist gestorben"));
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
        StatsRepository stats = this.plugin.getStatsService();

        if (winner != null) {
            this.broadcast(Messages.info(Keksturm.PREFIX, winner.getDisplayName(), " ",
                    Component.text("(", NamedTextColor.DARK_GRAY),
                    Component.join(JoinConfiguration.commas(true), winner.getPlayers().stream()
                            .map(player -> (Component) Component.text(player.getName(), winner.getColor().getTextColor())).toList()),
                    Component.text(")", NamedTextColor.DARK_GRAY), " hat den Turm gefüllt und die Runde gewonnen"));
            for (KtPlayer ktPlayer : winner.getPlayers()) {
                UUID uniqueId = ktPlayer.getUniqueId();
                Tasks.async(() -> {
                    stats.increment(uniqueId, KtStats.GAMES_WON);
                    CrimxAPI.get().coins().add(uniqueId, winCoins);
                });
            }
            winner.audience().sendMessage(Messages.info(Keksturm.PREFIX, "Du hast gewonnen ",
                    Messages.text("(+" + winCoins + " Coins)", NamedTextColor.GREEN)));
        } else {
            this.broadcast(Messages.info(Keksturm.PREFIX, "Kein Turm wurde rechtzeitig gefüllt, die Runde endet unentschieden"));
        }
        this.broadcast(Messages.info(Keksturm.PREFIX, "Rundendauer ", Messages.hl(minutes == 1 ? "eine Minute" : minutes + " Minuten"),
                ", platzierte Maschinen ", Messages.hl(game.getMachines().size())));
        for (KtPlayer ktPlayer : game.getPlayers()) {
            int cookies = ktPlayer.getCollectedCookies();
            UUID uniqueId = ktPlayer.getUniqueId();
            Tasks.async(() -> stats.increment(uniqueId, KtStats.COOKIES_COLLECTED, cookies));
        }

        Component title = winner != null ? winner.getDisplayName() : Component.text("Unentschieden", NamedTextColor.RED);
        Titles.send(this.audience(), title, Component.text(winner != null ? "hat das Spiel gewonnen" : "Kein Turm wurde gefüllt",
                NamedTextColor.GRAY), 10, 60, 10);
        List<Player> winners = winner != null ? winner.getMembers() : List.of();
        for (Player player : this.members()) {
            player.closeInventory();
            this.resetPlayer(player);
            boolean won = winners.contains(player);
            player.setGameMode(won ? org.bukkit.GameMode.ADVENTURE : org.bukkit.GameMode.SPECTATOR);
            if (won) {
                player.setAllowFlight(true);
            }
        }
        this.audience().playSound(ROUND_END_SOUND, Sound.Emitter.self());

        this.scoreboardHandler.endGame();
        this.startTimer(new MatchEndingTimer<>(this, Gamestate.ENDING, Keksturm.PREFIX));
        if (winner != null) {
            this.celebrate(winner);
        }
    }

    private void stopRoundTasks() {
        if (this.gameLoop != null) {
            this.gameLoop.cancel();
            this.gameLoop = null;
        }
        this.towerBuilder.remove();
        this.npcs.remove();
        if (this.game != null) {
            this.machineManager.removeLabels(this.game);
        }
    }

    // fireworks above the winners for ten seconds
    private void celebrate(KtTeam winner) {
        FireworkEffect effect = FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE)
                .withColor(winner.getColor().getArmorColor()).withFade(org.bukkit.Color.WHITE).trail(true).build();
        BukkitTask[] task = new BukkitTask[1];
        int[] runs = {0};
        task[0] = this.tasks().timer(() -> {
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
        this.tasks().later(() -> winner.getMembers().forEach(CrimxPaper.getInstance().getCosmeticManager()::playWinAnimation), 20L);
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
        this.setRole(player, MatchRole.SPECTATE);
        this.resetPlayer(player);
        player.setGameMode(org.bukkit.GameMode.SPECTATOR);
        Location spectator = this.getSpectatorSpawn();
        player.teleportAsync(spectator != null ? spectator : this.getLobbySpawn());
    }

    public @Nullable Location getSpectatorSpawn() {
        if (this.game == null || this.game.getArena().getSpectator() == null) {
            return null;
        }
        return this.game.toLocation(this.game.getArena().getSpectator());
    }

    /** @return the spawn in the waiting lobby of this match */
    public Location getLobbySpawn() {
        return this.lobby != null ? this.lobby.spawn() : Bukkit.getWorlds().getFirst().getSpawnLocation();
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
        return this.game != null && this.lobby != null;
    }

    /** @return {@code true} while a forced map is loading */
    public boolean isMapLoading() {
        return this.mapLoading;
    }

    public boolean isTestRound() {
        return this.testRound;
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

    public Keksturm getPlugin() {
        return this.plugin;
    }

    public Logger getLogger() {
        return this.plugin.getLogger();
    }

    public KtConfig getKtConfig() {
        return this.config;
    }

    public Variant getVariant() {
        return this.variant;
    }

    /** @return the round, {@code null} while the map is loading */
    public @Nullable KtGame getGameOrNull() {
        return this.game;
    }

    /** @return the round; only call where a map is loaded (game listeners, timers after preparing) */
    public KtGame getGame() {
        return Objects.requireNonNull(this.game, "no map loaded");
    }

    public MachineStructures getMachineStructures() {
        return this.plugin.getMachineStructures();
    }

    public StatsRepository getStatsService() {
        return this.plugin.getStatsService();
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
