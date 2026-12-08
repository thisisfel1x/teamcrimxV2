package de.fel1x.teamcrimx.bedwars;

import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.bedwars.arena.ArenaConfig;
import de.fel1x.teamcrimx.bedwars.game.BedWarsGame;
import de.fel1x.teamcrimx.bedwars.game.BedWarsPlayer;
import de.fel1x.teamcrimx.bedwars.game.BedWarsTeam;
import de.fel1x.teamcrimx.bedwars.game.ForceResult;
import de.fel1x.teamcrimx.bedwars.game.GameMode;
import de.fel1x.teamcrimx.bedwars.game.Gamestate;
import de.fel1x.teamcrimx.bedwars.inventory.ForcemapInventory;
import de.fel1x.teamcrimx.bedwars.listener.LobbyItems;
import de.fel1x.teamcrimx.bedwars.scoreboard.ScoreboardHandler;
import de.fel1x.teamcrimx.bedwars.spawner.SpawnerTask;
import de.fel1x.teamcrimx.bedwars.stats.BedWarsStats;
import de.fel1x.teamcrimx.bedwars.timer.IdleTimer;
import de.fel1x.teamcrimx.bedwars.timer.InGameTimer;
import de.fel1x.teamcrimx.bedwars.timer.LobbyTimer;
import de.fel1x.teamcrimx.bedwars.timer.PreparingTimer;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.match.MatchRole;
import de.fel1x.teamcrimx.crimxapi.match.MatchState;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.game.GamePlayers;
import de.fel1x.teamcrimx.crimxpaper.game.TestRound;
import de.fel1x.teamcrimx.crimxpaper.game.match.GameMatch;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchContext;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchEndingTimer;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchLobbies;
import de.fel1x.teamcrimx.crimxpaper.game.team.PartyTeams;
import de.fel1x.teamcrimx.crimxpaper.game.team.TeamSelectorGui;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimers;
import de.fel1x.teamcrimx.crimxpaper.game.vote.MapVote;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.crimxpaper.world.BlockPos;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * One BedWars round. The server runs several of them at once; each has its own waiting lobby (a
 * copy of the lobby world), its own copy of the map, teams, spawners, timers and scoreboards.
 * <p>
 * The mode comes from the match ({@code mode} property of the quick join variant), a {@code map}
 * property forces a map and switches the map vote off.
 */
public final class BedWarsMatch extends GameMatch {

    private static final net.kyori.adventure.sound.Sound BED_DESTROYED_SOUND = net.kyori.adventure.sound.Sound.sound(
            Sound.ENTITY_ENDER_DRAGON_GROWL, net.kyori.adventure.sound.Sound.Source.MASTER, 1f, 1f);
    private static final net.kyori.adventure.sound.Sound KILL_SOUND = net.kyori.adventure.sound.Sound.sound(
            Sound.ENTITY_EXPERIENCE_ORB_PICKUP, net.kyori.adventure.sound.Sound.Source.PLAYER, 1f, 1f);
    private static final net.kyori.adventure.sound.Sound ROUND_END_SOUND = net.kyori.adventure.sound.Sound.sound(
            Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, net.kyori.adventure.sound.Sound.Source.MASTER, 1f, 0.5f);

    private final BedWars plugin;
    private final GameMode mode;
    private final @Nullable String forcedMap;

    private @Nullable BedWarsGame game;
    private MatchLobbies.@Nullable MatchLobby lobby;
    private ScoreboardHandler scoreboardHandler;
    private TeamSelectorGui<BedWarsTeam> teamSelector;
    private ForcemapInventory forcemapInventory;
    private @Nullable MapVote<ArenaConfig> mapVote;
    private PartyTeams<BedWarsTeam> partyTeams;
    private boolean mapLoading;
    private int mapCopies;
    private @Nullable SpawnerTask spawnerTask;
    private final List<Villager> shops = new ArrayList<>();
    private final GameTimers<Gamestate> timers = new GameTimers<>(Gamestate.PREPARING, this::syncState);
    private boolean forcedStart;
    /** started with /start test or as test round from the lobby: one player is enough */
    private boolean testRound;
    /** a test round that started with a single team: being the last team left is no win */
    private boolean soloStart;

    public BedWarsMatch(BedWars plugin, MatchContext context) {
        super(context);
        this.plugin = plugin;
        GameMode requested = GameMode.byName(context.spec().stringProperty("mode"));
        this.mode = requested != null ? requested : plugin.getDefaultMode();
        this.forcedMap = context.spec().stringProperty("map");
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
            List<ArenaConfig> all = this.plugin.getArenas().findPlayable(this.mode);
            List<ArenaConfig> playable = all;
            if (this.forcedMap != null) {
                playable = playable.stream().filter(arena -> arena.getName().equalsIgnoreCase(this.forcedMap)).toList();
            }
            if (playable.isEmpty()) {
                throw new IllegalStateException("No playable map for mode " + this.mode.getName());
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
            this.game = new BedWarsGame(loaded.arena(), world);
            this.scoreboardHandler = new ScoreboardHandler(this, this.game);
            this.teamSelector = this.createTeamSelector();
            this.forcemapInventory = new ForcemapInventory(this, loaded.maps());
            // a map requested by the lobby is not voted on
            List<ArenaConfig> options = this.forcedMap == null ? MapVote.candidates(loaded.arena(), loaded.maps(),
                    this.plugin.getConfig().getInt("map-vote.options", 5)) : null;
            this.mapVote = options != null ? new MapVote<>(BedWars.PREFIX, BedWars.MAP_VOTE_PERMISSION, options,
                    ArenaConfig::getName, ArenaConfig::getBuilder, this.audience()) : null;
            this.partyTeams = this.createPartyTeams();
            mapLoaded.complete(null);
        }));
        // both parts complete on the main thread, so this runs there - before the manager lets players in
        return CompletableFuture.allOf(lobbyLoaded, mapLoaded).thenRun(() -> {
            if (!this.isClosed()) {
                this.plugin.getLogger().info(this.id() + ": map " + this.getGame().getArena().getName() + " (" + this.mode.getName() + ") loaded");
                this.startTimer(new IdleTimer(this));
            }
        });
    }

    private World loadMapWorld(SlimeWorld template) {
        String suffix = this.mapCopies++ == 0 ? "map" : "map" + this.mapCopies;
        World world = this.plugin.getMapWorlds().loadCopy(template, MatchLobbies.worldName(this, suffix));
        BedWars.prepareWorld(world);
        this.addWorld(world);
        return world;
    }

    // ---------------------------------------------------------------- match hooks

    @Override
    protected void onJoin(Player player, MatchRole role, boolean rejoin) {
        BedWarsGame game = this.getGame();
        if (rejoin) {
            this.rejoin(player);
            return;
        }
        // spectators get an entry too (without team), so chat and /stats work for them
        BedWarsPlayer bedWarsPlayer = game.join(player);
        this.loadStats(player, bedWarsPlayer);
        this.resetPlayer(player);
        this.scoreboardHandler.handleJoin(player);

        if (role == MatchRole.PLAY && this.getGamestate().isLobbyPhase()) {
            game.getLobbyPlayers().add(player);
            player.setGameMode(org.bukkit.GameMode.ADVENTURE);
            player.getInventory().setItem(LobbyItems.SLOT_TEAMS, LobbyItems.TEAMS);
            player.getInventory().setItem(LobbyItems.SLOT_LEAVE, LobbyItems.LEAVE);
            if (player.hasPermission(ForcemapInventory.PERMISSION)) {
                player.getInventory().setItem(LobbyItems.SLOT_FORCEMAP, LobbyItems.FORCEMAP);
            }
            if (this.mapVote != null && this.mapVote.isOpen() && player.hasPermission(BedWars.MAP_VOTE_PERMISSION)) {
                player.getInventory().setItem(LobbyItems.SLOT_MAP_VOTE, MapVote.HOTBAR_ITEM);
            }
            player.teleport(this.getLobbySpawn());
            this.broadcast(GamePlayers.joinMessage(player));
            this.scoreboardHandler.updatePlayers();
            this.checkLobbyState();
            this.partyTeams.handleJoin(player);
            return;
        }

        // during the round and afterwards everybody new watches
        this.makeSpectator(player);
    }

    private void loadStats(Player player, BedWarsPlayer bedWarsPlayer) {
        UUID uniqueId = player.getUniqueId();
        String name = player.getName();
        Tasks.async(() -> this.plugin.getStatsService().load(uniqueId, name), bedWarsPlayer::setStats);
    }

    // a player whose team still has its bed comes back onto the island
    private void rejoin(Player player) {
        BedWarsGame game = this.getGame();
        BedWarsPlayer bedWarsPlayer = game.rejoin(player);
        if (bedWarsPlayer == null || bedWarsPlayer.getTeam() == null) {
            this.makeSpectator(player);
            return;
        }
        BedWarsTeam team = bedWarsPlayer.getTeam();
        this.resetPlayer(player);
        this.scoreboardHandler.handleJoin(player);
        this.scoreboardHandler.setTeam(player, team);
        player.setGameMode(org.bukkit.GameMode.SURVIVAL);
        player.teleport(game.toLocation(Objects.requireNonNull(team.getConfig().getSpawn())));
        bedWarsPlayer.setSpawnProtection(this.getSpawnProtectionMillis());
        this.broadcast(Messages.info(BedWars.PREFIX, player.displayName(), " ist zurück im Spiel"));
        this.scoreboardHandler.updateTeams();
    }

    @Override
    protected boolean canRejoin(UUID uniqueId) {
        if (this.game == null || this.getGamestate() != Gamestate.INGAME) {
            return false;
        }
        BedWarsPlayer bedWarsPlayer = this.game.get(uniqueId);
        BedWarsTeam team = bedWarsPlayer != null ? bedWarsPlayer.getTeam() : null;
        return team != null && team.isBedAlive() && !team.isEliminated();
    }

    @Override
    protected void onQuit(Player player) {
        BedWarsGame game = this.getGame();
        BedWarsPlayer bedWarsPlayer = game.get(player);
        BedWarsTeam team = bedWarsPlayer != null ? bedWarsPlayer.getTeam() : null;
        boolean alive = game.isAlive(player);

        if (this.getGamestate().isLobbyPhase() || alive) {
            this.broadcast(GamePlayers.quitMessage(player));
        }
        this.scoreboardHandler.handleQuit(player);
        this.plugin.getShopGui().remove(player);
        if (this.mapVote != null) {
            this.mapVote.remove(player.getUniqueId());
        }

        if (this.getGamestate().isLobbyPhase()) {
            // the team slot is free again
            game.remove(player);
            if (team != null) {
                this.teamSelector.update(team);
            }
            this.scoreboardHandler.updatePlayers();
            this.checkLobbyState();
            return;
        }

        if (bedWarsPlayer != null && team == null) {
            game.remove(player);
        }
        if (this.getGamestate() == Gamestate.INGAME && alive && bedWarsPlayer != null && team != null) {
            // leaving during a fight counts as a kill of the last attacker
            UUID damager = bedWarsPlayer.getRecentDamager(BedWars.COMBAT_TAG_MILLIS);
            Player killer = damager != null ? Bukkit.getPlayer(damager) : null;
            if (killer != null && this.contains(killer)) {
                this.handleDeath(player, killer);
            }
            // the entry stays: with the bed alive the player can come back (rejoin)
            bedWarsPlayer.setAlive(false);
            this.eliminateIfEmpty(team);
            this.scoreboardHandler.updateTeams();
        }
    }

    @Override
    protected void onClose() {
        this.timers.stop();
        if (this.spawnerTask != null) {
            this.spawnerTask.stop();
        }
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
            this.plugin.getShopGui().remove(player);
        }
    }

    @Override
    public int maxPlayers() {
        return this.mode.getSlots();
    }

    @Override
    public @Nullable String mapName() {
        return this.game != null ? this.game.getArena().getName() : null;
    }

    @Override
    public String motd() {
        return (this.game != null ? this.game.getArena().getName() : "Lädt") + " " + this.mode.getName();
    }

    @Override
    public Map<String, Object> properties() {
        return Map.of("mode", this.mode.getName());
    }

    // ---------------------------------------------------------------- map

    /**
     * Loads another map of the same mode before the round. The waiting players are in the lobby
     * world, so the map can simply be swapped; teams keep their players.
     */
    public ForceResult forceMap(ArenaConfig map) {
        BedWarsGame game = this.getGame();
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
        BedWarsGame game = this.getGame();
        this.mapLoading = true;
        CrimxAPI.get().async(() -> this.plugin.readMap(map.getName())).whenComplete((slimeWorld, throwable) -> Tasks.sync(() -> {
            this.mapLoading = false;
            if (this.isClosed()) {
                return;
            }
            if (throwable != null) {
                this.plugin.getLogger().log(Level.SEVERE, "Forced map " + map.getName() + " could not be loaded", throwable);
                this.broadcast(Messages.error(BedWars.PREFIX, "Die Map ", Messages.hl(map.getName()), " konnte nicht geladen werden"));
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
                this.broadcast(Messages.info(BedWars.PREFIX, "Die Map wurde zu ", Messages.hl(map.getName()),
                        Messages.text(" (von " + map.getBuilder() + ")", NamedTextColor.DARK_GRAY), " geändert"));
            }
        }));
    }

    // ---------------------------------------------------------------- game flow

    public void startTimer(GameTimer<?, Gamestate> next) {
        this.timers.start(next);
    }

    public @Nullable GameTimer<?, Gamestate> getTimer() {
        return this.timers.current();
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

    private TeamSelectorGui<BedWarsTeam> createTeamSelector() {
        return new TeamSelectorGui<>(BedWars.PREFIX, new TeamSelectorGui.Handler<>() {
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
                return BedWarsMatch.this.isLocked();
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
                return BedWarsMatch.this.isLocked();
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
        if (!this.isPlayable()) {
            return;
        }
        int players = this.getGame().getLobbyPlayers().size();
        // test round from the lobby: starts as soon as the admin is there
        if (players > 0 && !this.forcedStart && this.getGamestate().isLobbyPhase() && TestRound.isRequested(this.properties())) {
            this.forceStart(true);
        }
        if (this.getGamestate() == Gamestate.IDLE && players >= this.getMinPlayers()) {
            this.startTimer(new LobbyTimer(this, this.plugin.getConfig().getInt("lobby-countdown", 60)));
        } else if (this.getGamestate() == Gamestate.LOBBY && players < this.getMinPlayers()) {
            this.forcedStart = false;
            this.testRound = false;
            this.broadcast(Messages.error(BedWars.PREFIX, "Der Countdown wurde abgebrochen, da zu wenige Spieler online sind"));
            this.startTimer(new IdleTimer(this));
        }
        // full round: no need to wait
        if (this.timers.current() instanceof LobbyTimer lobbyTimer && players >= this.mode.getSlots()) {
            lobbyTimer.shorten(LobbyTimer.FULL_COUNTDOWN);
        }
    }

    public void forceStart() {
        this.forceStart(false);
    }

    /**
     * Shortens the countdown.
     *
     * @param test test round: starts with a single player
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

    /**
     * Puts everybody into a team and onto their island.
     */
    public void startRound() {
        BedWarsGame game = this.getGame();
        game.assignMissingTeams();
        // everybody chose the same team: a round needs at least two teams
        if (game.getLobbyPlayers().size() >= 2 && game.getTeams().stream().filter(team -> !team.getMembers().isEmpty()).count() < 2) {
            game.redistribute();
            this.broadcast(Messages.info(BedWars.PREFIX, "Alle Spieler waren im selben Team, die Teams wurden neu verteilt"));
        }

        this.soloStart = this.testRound && game.getTeams().stream().filter(team -> !team.getMembers().isEmpty()).count() < 2;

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
            player.sendMessage(Messages.info(BedWars.PREFIX, "Du spielst in ", team.getDisplayName()));
            CrimxPaper.getInstance().getCosmeticManager().stopActive(player);
            UUID uniqueId = player.getUniqueId();
            Tasks.async(() -> this.plugin.getStatsService().increment(uniqueId, BedWarsStats.GAMES_PLAYED));
        }
        game.getLobbyPlayers().clear();

        this.spawnShops(game);
        this.spawnerTask = new SpawnerTask(game);
        this.spawnerTask.start(this.tasks());
        this.scoreboardHandler.startGame();
        this.startTimer(new InGameTimer(this));
        Titles.send(this.audience(), Component.text("BedWars", NamedTextColor.RED),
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
                entity.getPersistentDataContainer().set(this.plugin.getShopKey(), PersistentDataType.BYTE, (byte) 1);
            });
            this.shops.add(villager);
        }
    }

    // ---------------------------------------------------------------- beds and deaths

    /**
     * An enemy broke the bed of a team.
     */
    public void destroyBed(BedWarsTeam team, Player destroyer) {
        BedWarsGame game = this.getGame();
        team.setBedAlive(false);
        this.removeBed(team);

        this.audience().playSound(BED_DESTROYED_SOUND, net.kyori.adventure.sound.Sound.Emitter.self());
        this.broadcast(Messages.info(BedWars.PREFIX, "Das Bett von ", team.getDisplayName(), " wurde von ", destroyer.displayName(), " zerstört"));
        Titles.send(team.audience(), Component.text("Bett zerstört", NamedTextColor.RED),
                Component.text("Du kannst nicht mehr respawnen", NamedTextColor.GRAY), 5, 50, 10);
        UUID uniqueId = destroyer.getUniqueId();
        Tasks.async(() -> this.plugin.getStatsService().increment(uniqueId, BedWarsStats.BEDS_DESTROYED));
        this.scoreboardHandler.updateTeams();

        // a team whose last players already died is gone now
        if (game.getAliveMembers(team) == 0) {
            this.eliminateIfEmpty(team);
        }
    }

    /** Removes the bed blocks without drops */
    public void removeBed(BedWarsTeam team) {
        BedWarsGame game = this.getGame();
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
        BedWarsGame game = this.getGame();
        BedWarsPlayer bedWarsPlayer = game.get(player);
        if (bedWarsPlayer == null || bedWarsPlayer.getTeam() == null || !bedWarsPlayer.isAlive()) {
            return;
        }
        BedWarsTeam team = bedWarsPlayer.getTeam();
        bedWarsPlayer.clearDamage();

        if (killer != null && killer != player) {
            this.broadcast(Messages.info(BedWars.PREFIX, player.displayName(), " wurde von ", killer.displayName(), " getötet"));
            BedWarsPlayer killerPlayer = game.get(killer);
            if (killerPlayer != null) {
                killerPlayer.addRoundKill();
            }
            killer.playSound(KILL_SOUND, net.kyori.adventure.sound.Sound.Emitter.self());
            UUID killerId = killer.getUniqueId();
            Tasks.async(() -> this.plugin.getStatsService().increment(killerId, BedWarsStats.KILLS));
        } else {
            this.broadcast(Messages.info(BedWars.PREFIX, player.displayName(), " ist gestorben"));
        }
        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> this.plugin.getStatsService().increment(uniqueId, BedWarsStats.DEATHS));

        if (!team.isBedAlive()) {
            bedWarsPlayer.setAlive(false);
            player.sendMessage(Messages.error(BedWars.PREFIX, "Du bist ausgeschieden"));
            this.scoreboardHandler.setTeam(player, null);
            this.eliminateIfEmpty(team);
        }
        this.scoreboardHandler.updateTeams();
    }

    /**
     * Removes a team from the round once none of its players is alive any more.
     */
    public void eliminateIfEmpty(BedWarsTeam team) {
        BedWarsGame game = this.getGame();
        if (team.isEliminated() || game.getAliveMembers(team) > 0) {
            return;
        }
        team.setEliminated(true);
        if (team.isBedAlive()) {
            team.setBedAlive(false);
            this.removeBed(team);
        }
        this.broadcast(Messages.info(BedWars.PREFIX, team.getDisplayName(), " wurde ausgelöscht"));
        this.scoreboardHandler.updateTeams();
        this.checkWin();
    }

    public void checkWin() {
        if (this.getGamestate() != Gamestate.INGAME || this.game == null) {
            return;
        }
        List<BedWarsTeam> alive = this.game.getAliveTeams();
        // a test round with one team goes on until that team is gone
        if (alive.size() == 1 && this.soloStart) {
            return;
        }
        if (alive.size() <= 1) {
            this.finish(alive.isEmpty() ? null : alive.getFirst());
        }
    }

    public void finish(@Nullable BedWarsTeam winner) {
        if (this.getGamestate() == Gamestate.ENDING) {
            return;
        }
        int winCoins = this.plugin.getConfig().getInt("coins.win", 100);
        if (this.spawnerTask != null) {
            this.spawnerTask.stop();
        }

        if (winner != null) {
            List<Player> winners = winner.getMembers().stream().filter(Player::isOnline).toList();
            this.broadcast(Messages.info(BedWars.PREFIX, winner.getDisplayName(), " ",
                    Component.text("(", NamedTextColor.DARK_GRAY),
                    Component.join(JoinConfiguration.commas(true), winners.stream().map(Player::displayName).toList()),
                    Component.text(")", NamedTextColor.DARK_GRAY), " hat die Runde gewonnen"));
            for (Player player : winners) {
                UUID uniqueId = player.getUniqueId();
                Tasks.async(() -> {
                    this.plugin.getStatsService().increment(uniqueId, BedWarsStats.GAMES_WON);
                    CrimxAPI.get().coins().add(uniqueId, winCoins);
                });
            }
            winner.audience().sendMessage(Messages.info(BedWars.PREFIX, "Du hast gewonnen ", Messages.text("(+" + winCoins + " Coins)", NamedTextColor.GREEN)));
        } else {
            this.broadcast(Messages.info(BedWars.PREFIX, "Die Runde endet unentschieden"));
        }

        Component title = winner != null ? winner.getDisplayName() : Component.text("Niemand", NamedTextColor.RED);
        Titles.send(this.audience(), title, Component.text("hat das Spiel gewonnen", NamedTextColor.GRAY), 10, 60, 10);
        for (Player player : this.members()) {
            player.closeInventory();
            this.resetPlayer(player);
            boolean won = winner != null && winner.getMembers().contains(player);
            player.setGameMode(won ? org.bukkit.GameMode.ADVENTURE : org.bukkit.GameMode.SPECTATOR);
            if (won) {
                player.setAllowFlight(true);
            }
        }
        this.audience().playSound(ROUND_END_SOUND, net.kyori.adventure.sound.Sound.Emitter.self());

        this.scoreboardHandler.endGame();
        this.startTimer(new MatchEndingTimer<>(this, Gamestate.ENDING, BedWars.PREFIX));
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
        task[0] = this.tasks().timer(() -> {
            if (runs[0]++ >= 10 || this.getGamestate() != Gamestate.ENDING) {
                task[0].cancel();
                return;
            }
            for (Player player : winner.getMembers()) {
                if (player.isOnline() && this.contains(player)) {
                    player.getWorld().spawn(player.getLocation().add(0, 1, 0), Firework.class, firework -> {
                        var meta = firework.getFireworkMeta();
                        meta.addEffect(effect);
                        meta.setPower(1);
                        firework.setFireworkMeta(meta);
                    });
                }
            }
        }, 0L, 20L);
        this.tasks().later(() -> winner.getMembers().stream().filter(player -> player.isOnline() && this.contains(player))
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
        return this.forcedStart ? (this.testRound ? 1 : 2) : Math.min(this.mode.getMinPlayers(), this.mode.getSlots());
    }

    /** @return {@code true} once teams can no longer be changed */
    public boolean isLocked() {
        return !this.getGamestate().isLobbyPhase()
                || (this.timers.current() instanceof LobbyTimer lobbyTimer && lobbyTimer.getCountdown() <= LobbyTimer.LOCK_SECONDS);
    }

    public long getSpawnProtectionMillis() {
        return this.plugin.getConfig().getLong("spawn-protection-seconds", 2) * 1000;
    }

    public int getRoundSeconds() {
        return this.timers.current() instanceof InGameTimer inGameTimer ? inGameTimer.getSeconds() : 0;
    }

    public GameMode getMode() {
        return this.mode;
    }

    public BedWars getPlugin() {
        return this.plugin;
    }

    /** @return the round, {@code null} while the map is loading */
    public @Nullable BedWarsGame getGameOrNull() {
        return this.game;
    }

    /** @return the round; only call where a map is loaded (game listeners, timers after preparing) */
    public BedWarsGame getGame() {
        return Objects.requireNonNull(this.game, "no map loaded");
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
}
