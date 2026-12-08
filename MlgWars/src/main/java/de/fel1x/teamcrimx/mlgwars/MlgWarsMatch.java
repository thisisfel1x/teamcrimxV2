package de.fel1x.teamcrimx.mlgwars;

import com.infernalsuite.asp.api.world.SlimeWorld;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.match.MatchRole;
import de.fel1x.teamcrimx.crimxapi.match.MatchState;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.GamePlayers;
import de.fel1x.teamcrimx.crimxpaper.game.TestRound;
import de.fel1x.teamcrimx.crimxpaper.game.match.GameMatch;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchContext;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchLobbies;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimers;
import de.fel1x.teamcrimx.crimxpaper.game.vote.MapVote;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.Cuboid;
import de.fel1x.teamcrimx.crimxpaper.world.Position;
import de.fel1x.teamcrimx.mlgwars.enums.Size;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.gamestate.GamestateHandler;
import de.fel1x.teamcrimx.mlgwars.inventories.ForcemapInventory;
import de.fel1x.teamcrimx.mlgwars.inventories.GameTypeVoteInventory;
import de.fel1x.teamcrimx.mlgwars.inventories.GameTypeVoteInventory.ImplementedMode;
import de.fel1x.teamcrimx.mlgwars.inventories.SpectatorInventory;
import de.fel1x.teamcrimx.mlgwars.inventories.TeamInventory;
import de.fel1x.teamcrimx.mlgwars.kit.rework.InventoryKitManager;
import de.fel1x.teamcrimx.mlgwars.maphandler.MapManager;
import de.fel1x.teamcrimx.mlgwars.maphandler.MapManager.ForceResult;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.GameType;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.SoloGameType;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.TeamGameType;
import de.fel1x.teamcrimx.mlgwars.objects.GameMap;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import de.fel1x.teamcrimx.mlgwars.objects.MlgWarsTeam;
import de.fel1x.teamcrimx.mlgwars.scoreboard.ScoreboardHandler;
import de.fel1x.teamcrimx.mlgwars.stats.StatsService;
import de.fel1x.teamcrimx.mlgwars.timer.IdleTimer;
import de.fel1x.teamcrimx.mlgwars.timer.LobbyTimer;
import de.fel1x.teamcrimx.mlgwars.utils.WinDetection;
import me.libraryaddict.disguise.DisguiseAPI;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * One MlgWars round. The server runs several of them at once; each has its own waiting lobby (a
 * copy of the lobby world), its own copy of the map, teams, kits, timers and scoreboards.
 * <p>
 * Solo or team comes from the match ({@code team} property of the quick join variant), a
 * {@code map} property forces a map and switches the map vote off. Nobody rejoins a running round
 * as player: who left comes back as spectator.
 */
public final class MlgWarsMatch extends GameMatch {

    private final MlgWars plugin;
    private final boolean team;
    private final @Nullable String forcedMap;
    private final Data data = new Data();
    private final GamestateHandler gamestateHandler = new GamestateHandler();
    private final GameTimers<Gamestate> timers;
    private final ScoreboardHandler scoreboardHandler;
    private final SpectatorInventory spectatorInventory;
    private final GameTypeVoteInventory gameTypeVoteInventory;

    private MatchLobbies.@Nullable MatchLobby lobby;
    private @Nullable GameMap map;
    private @Nullable World world;
    private int mapCopies;
    private boolean mapLoading;
    private GameType gameType;
    private @Nullable TeamInventory teamInventory;
    private @Nullable ForcemapInventory forcemapInventory;
    private @Nullable MapVote<GameMap> mapVote;
    private @Nullable ImplementedMode forcedMode;
    private int itemMultiplier = 1;
    private int teamSize;
    private boolean forcedStart;
    /** started with /start test or as test round from the lobby: one player is enough */
    private boolean testRound;
    /** a test round that started with a single team: being the last team left is no win */
    private boolean soloStart;

    public MlgWarsMatch(MlgWars plugin, MatchContext context) {
        super(context);
        this.plugin = plugin;
        Object team = context.spec().properties().get("team");
        this.team = team instanceof Boolean value ? value : Boolean.parseBoolean(String.valueOf(team));
        this.teamSize = this.team ? 2 : 1;
        this.forcedMap = context.spec().stringProperty("map");
        this.timers = new GameTimers<>(Gamestate.PREPARING, this.gamestateHandler::setGamestate, this::syncState);
        this.gameType = this.team ? new TeamGameType(this) : new SoloGameType(this);
        this.scoreboardHandler = new ScoreboardHandler(this);
        this.spectatorInventory = new SpectatorInventory(this);
        this.gameTypeVoteInventory = new GameTypeVoteInventory(this);
    }

    // ---------------------------------------------------------------- loading

    private record LoadedMap(GameMap map, SlimeWorld world, List<GameMap> candidates) {
    }

    @Override
    protected CompletableFuture<Void> load() {
        CompletableFuture<Void> lobbyLoaded = this.plugin.getLobbies().create(this).thenAccept(lobby -> this.lobby = lobby);
        CompletableFuture<Void> mapLoaded = new CompletableFuture<>();
        MapManager maps = this.plugin.getMapManager();
        CrimxAPI.get().async(() -> {
            List<GameMap> playable = maps.getPlayable(this.team);
            if (this.forcedMap != null) {
                playable = playable.stream().filter(map -> map.name().equalsIgnoreCase(this.forcedMap)).toList();
            }
            if (playable.isEmpty()) {
                throw new IllegalStateException("No playable " + (this.team ? "team" : "solo") + " map");
            }
            GameMap map = playable.get(ThreadLocalRandom.current().nextInt(playable.size()));
            return new LoadedMap(map, maps.readWorld(map), maps.getVoteCandidates(map));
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
            if (!this.applyMap(loaded.map(), world)) {
                mapLoaded.completeExceptionally(new IllegalStateException("Map " + loaded.map().name() + " is incomplete"));
                return;
            }
            this.forcemapInventory = new ForcemapInventory(this);
            // a map requested by the lobby is not voted on
            List<GameMap> options = this.forcedMap == null ? MapVote.candidates(loaded.map(), loaded.candidates(),
                    this.plugin.getConfig().getInt("map-vote.options", 5)) : null;
            this.mapVote = options != null ? new MapVote<>(Prefix.MLGWARS, MlgWars.MAP_VOTE_PERMISSION, options,
                    GameMap::name, GameMap::builder, this.audience()) : null;
            this.scoreboardHandler.updateMode();
            mapLoaded.complete(null);
        }));
        // both parts complete on the main thread, so this runs there - before the manager lets players in
        return CompletableFuture.allOf(lobbyLoaded, mapLoaded).thenRun(() -> {
            if (!this.isClosed()) {
                this.plugin.getLogger().info(this.id() + ": map " + Objects.requireNonNull(this.map).name()
                        + " (" + this.map.size().getName() + ") loaded");
                this.startTimer(new IdleTimer(this));
            }
        });
    }

    private World loadMapWorld(SlimeWorld template) {
        String suffix = this.mapCopies++ == 0 ? "map" : "map" + this.mapCopies;
        World world = this.plugin.getMapManager().getWorlds().loadCopy(template, MatchLobbies.worldName(this, suffix));
        this.addWorld(world);
        return world;
    }

    // positions, regions and teams of a map; a broken map leaves the current one untouched
    private boolean applyMap(GameMap map, World world) {
        if (!map.missing().isEmpty()) {
            this.plugin.getLogger().warning("Map " + map.name() + " cannot be loaded, missing: " + String.join(", ", map.missing()));
            return false;
        }
        Map<String, Location> locations = new HashMap<>();
        for (Map.Entry<String, Position> entry : map.positions().entrySet()) {
            locations.put(entry.getKey(), entry.getValue().toLocation(world));
        }
        Location spectator = locations.get("spectator");
        MapManager.prepareWorld(world, spectator);
        this.data.setSpectatorSpawn(spectator);
        this.data.setMapRegion(new Cuboid(locations.get("loc1"), locations.get("loc2")));
        this.data.setMiddleRegion(new Cuboid(locations.get("middle1"), locations.get("middle2")));
        this.data.getPlayerSpawns().clear();
        for (int i = 1; i <= map.size().getMaxTeams(); i++) {
            this.data.getPlayerSpawns().add(locations.get(String.valueOf(i)));
        }
        this.rebuildTeams(map.size());

        World previous = this.world;
        this.map = map;
        this.world = world;
        this.teamSize = map.size().getTeamSize();
        if (previous != null && !previous.equals(world)) {
            this.removeWorld(previous);
        }
        if (this.teamInventory == null) {
            this.teamInventory = new TeamInventory(this);
        } else {
            this.teamInventory.rebuild();
        }
        this.scoreboardHandler.updateMap();
        this.changed();
        return true;
    }

    // players keep their team if it still exists on the new map
    private void rebuildTeams(Size size) {
        List<GamePlayer> gamePlayers = new ArrayList<>(this.data.getGamePlayers().values());
        int[] previousTeams = gamePlayers.stream().mapToInt(GamePlayer::getPlayerMlgWarsTeamId).toArray();

        this.data.getGameTeams().clear();
        for (int i = 0; i < size.getMaxTeams(); i++) {
            float hue = (float) i / size.getMaxTeams();
            TextColor color = TextColor.color(java.awt.Color.HSBtoRGB(hue, 0.85f, 1f) & 0xFFFFFF);
            this.data.getGameTeams().put(i, new MlgWarsTeam(i, size.getTeamSize(), color));
        }
        for (int i = 0; i < gamePlayers.size(); i++) {
            GamePlayer gamePlayer = gamePlayers.get(i);
            gamePlayer.clearTeam();
            MlgWarsTeam team = this.data.getGameTeams().get(previousTeams[i]);
            if (team != null) {
                gamePlayer.setTeam(team);
            }
        }
    }

    // ---------------------------------------------------------------- match hooks

    @Override
    protected void onJoin(Player player, MatchRole role, boolean rejoin) {
        GamePlayer gamePlayer = new GamePlayer(this, player);
        gamePlayer.reset();
        gamePlayer.load();

        if (!rejoin && role == MatchRole.PLAY && this.gamestateHandler.isLobbyPhase()) {
            this.data.getPlayers().add(player);
            gamePlayer.setJoinItems();
            player.teleport(this.getLobbySpawn());
            this.scoreboardHandler.setLobbyScoreboard(player);
            this.broadcast(GamePlayers.joinMessage(player));
            this.changed();
            this.checkLobbyState();
            return;
        }

        // during the round everybody new (also who left it) watches
        this.setRole(player, MatchRole.SPECTATE);
        gamePlayer.activateSpectatorMode();
        player.teleport(this.getSpectatorSpawn());
        this.scoreboardHandler.setIngameScoreboard(player);
        this.scoreboardHandler.addTeamViewer(player);
    }

    @Override
    protected boolean canRejoin(UUID uniqueId) {
        return this.gamestateHandler.isRunning() && this.data.getParticipants().contains(uniqueId);
    }

    @Override
    protected void onQuit(Player player) {
        if (this.mapVote != null) {
            this.mapVote.remove(player.getUniqueId());
        }
        GamePlayer gamePlayer = this.data.get(player);
        if (gamePlayer == null) {
            return;
        }
        boolean wasPlaying = gamePlayer.isPlayer();
        if (wasPlaying) {
            this.broadcast(GamePlayers.quitMessage(player));
        }
        this.gameTypeVoteInventory.quit(player);
        this.plugin.getKitInventory().invalidate(player);
        this.scoreboardHandler.remove(player);
        this.scoreboardHandler.removeTeamViewer(player);

        if (this.gamestateHandler.isLobbyPhase() || this.gamestateHandler.getGamestate() == Gamestate.PREPARING) {
            int team = gamePlayer.getPlayerMlgWarsTeamId();
            gamePlayer.leaveTeam();
            if (this.teamInventory != null) {
                this.teamInventory.update(team);
            }
            this.data.getPlayers().remove(player);
            this.data.getGamePlayers().remove(player.getUniqueId());
            this.checkLobbyState();
            return;
        }

        if (wasPlaying && this.gamestateHandler.isRunning()) {
            this.dropInventory(player);
            this.gameType.quit(player);
            WinDetection.eliminate(this, gamePlayer);
            this.spectatorInventory.refresh();
        }
        gamePlayer.disableKit();
        this.data.getPlayers().remove(player);
        this.data.getSpectators().remove(player);
        this.data.getGamePlayers().remove(player.getUniqueId());
    }

    private void dropInventory(Player player) {
        Location location = player.getLocation();
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && !item.getType().isAir()) {
                location.getWorld().dropItemNaturally(location, item);
            }
        }
        int experience = player.getTotalExperience();
        if (experience > 0) {
            location.getWorld().spawn(location, ExperienceOrb.class, orb -> orb.setExperience(experience));
        }
        player.getInventory().clear();
    }

    @Override
    protected void onClose() {
        this.timers.stop();
        for (GamePlayer gamePlayer : this.data.getGamePlayers().values()) {
            gamePlayer.disableKit();
            Player player = gamePlayer.getPlayer();
            if (DisguiseAPI.isDisguised(player)) {
                DisguiseAPI.undisguiseToAll(player);
            }
            this.plugin.getKitInventory().invalidate(player);
        }
        this.gameType.close();
        this.scoreboardHandler.closeAll();
        if (this.mapVote != null) {
            this.mapVote.cancel();
        }
        if (this.lobby != null) {
            this.lobby.close();
        }
    }

    @Override
    public int maxPlayers() {
        return this.map != null ? this.map.size().getSize() : 8;
    }

    @Override
    public @Nullable String mapName() {
        return this.map != null ? this.map.name() : null;
    }

    @Override
    public String motd() {
        return this.map != null ? this.map.name() + " " + this.map.size().getName() : (this.team ? "Team" : "Solo");
    }

    @Override
    public Map<String, Object> properties() {
        return Map.of("team", this.team, "teamSize", this.teamSize);
    }

    // the network sees the state of the match
    private void syncState() {
        this.setState(switch (this.timers.state()) {
            case PREPARING -> MatchState.LOADING;
            case IDLE, LOBBY -> MatchState.WAITING;
            case DELAY, PREGAME, INGAME -> MatchState.RUNNING;
            case ENDING -> MatchState.ENDING;
        });
    }

    // ---------------------------------------------------------------- map

    /**
     * Checks whether a map may replace the current one. Nobody is ever kicked for a map change:
     * a map with fewer slots is refused unless {@code forcemap.allow-smaller-maps} is enabled
     * and everybody in the match still fits.
     *
     * @param ignoreCountdown {@code true} for the map vote, which ends when the countdown may already be short
     */
    private ForceResult canForce(GameMap map, boolean ignoreCountdown) {
        if (!this.gamestateHandler.isLobbyPhase() || (!ignoreCountdown && this.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS)) {
            return ForceResult.TOO_LATE;
        }
        if (this.mapLoading) {
            return ForceResult.LOADING;
        }
        if (!map.missing().isEmpty()) {
            return ForceResult.BROKEN;
        }
        GameMap selected = this.map;
        if (selected == null) {
            return ForceResult.SUCCESS;
        }
        if (map.name().equalsIgnoreCase(selected.name())) {
            return ForceResult.ALREADY_SELECTED;
        }
        if (map.size().getTeamSize() != selected.size().getTeamSize()) {
            return ForceResult.WRONG_TEAM_SIZE;
        }
        boolean allowSmaller = this.plugin.getConfig().getBoolean("forcemap.allow-smaller-maps", false);
        boolean smaller = map.size().getSize() < selected.size().getSize();
        if ((smaller && !allowSmaller) || map.size().getSize() < this.data.getPlayers().size()) {
            return ForceResult.TOO_SMALL;
        }
        return ForceResult.SUCCESS;
    }

    /**
     * Starts loading another map. Players keep their team if it still exists on the new map.
     *
     * @return {@link ForceResult#SUCCESS} if the map is being loaded
     */
    public ForceResult forceMap(GameMap map) {
        ForceResult result = this.canForce(map, false);
        if (result != ForceResult.SUCCESS) {
            return result;
        }
        this.cancelMapVote();
        this.swapMap(map, loaded -> {
            if (loaded) {
                this.broadcast(Messages.info(Prefix.MLGWARS, "Die Map wurde zu ", Messages.hl(map.name()),
                        Messages.text(" (" + map.size().getName() + ")", NamedTextColor.DARK_GRAY), " geändert"));
            } else {
                // the old map stays loaded, the round remains playable
                this.broadcast(Messages.error(Prefix.MLGWARS, "Die Map ", Messages.hl(map.name()), " konnte nicht geladen werden"));
            }
        });
        return ForceResult.SUCCESS;
    }

    /**
     * Ends the map vote shortly before the map is locked and loads the winner if it is not the current map.
     * The vote itself already told everybody which map is played.
     */
    public void finishMapVote() {
        if (this.mapVote == null) {
            return;
        }
        GameMap winner = this.mapVote.finish();
        if (winner == null || this.canForce(winner, true) != ForceResult.SUCCESS) {
            return;
        }
        this.swapMap(winner, loaded -> {
            if (!loaded) {
                this.broadcast(Messages.error(Prefix.MLGWARS, "Die Map ", Messages.hl(winner.name()), " konnte nicht geladen werden"));
            }
        });
    }

    /** A forcemap replaces the vote */
    public void cancelMapVote() {
        if (this.mapVote != null) {
            this.mapVote.cancel();
        }
    }

    // the waiting players are in the lobby world, so the map world can simply be swapped
    private void swapMap(GameMap map, Consumer<Boolean> done) {
        this.mapLoading = true;
        CrimxAPI.get().async(() -> this.plugin.getMapManager().readWorld(map)).whenComplete((slimeWorld, throwable) -> Tasks.sync(() -> {
            this.mapLoading = false;
            if (this.isClosed()) {
                return;
            }
            if (throwable != null) {
                this.plugin.getLogger().log(Level.WARNING, "World of map " + map.name() + " could not be read", throwable);
                done.accept(false);
                return;
            }
            if (!this.gamestateHandler.isLobbyPhase()) {
                return;
            }
            World world = this.loadMapWorld(slimeWorld);
            boolean applied = this.applyMap(map, world);
            if (!applied) {
                this.removeWorld(world);
            }
            done.accept(applied);
        }));
    }

    public @Nullable GameMap getSelectedMap() {
        return this.map;
    }

    /** @return {@code true} while a forced or voted map is loading */
    public boolean isMapLoading() {
        return this.mapLoading;
    }

    // ---------------------------------------------------------------- game flow

    /**
     * Stops the active timer and starts the next phase.
     */
    public void startTimer(GameTimer<?, Gamestate> next) {
        this.timers.start(next);
    }

    public @Nullable GameTimer<?, Gamestate> getTimer() {
        return this.timers.current();
    }

    /**
     * Starts the countdown when enough players are in the match and aborts it when too many left.
     */
    public void checkLobbyState() {
        int players = this.data.getPlayers().size();
        Gamestate gamestate = this.gamestateHandler.getGamestate();

        // test round from the lobby: starts as soon as the admin is there
        if (players > 0 && !this.forcedStart && this.gamestateHandler.isLobbyPhase() && TestRound.isRequested(this.properties())) {
            this.forceStart(true);
            gamestate = this.gamestateHandler.getGamestate();
        }
        if (gamestate == Gamestate.IDLE && players >= this.getMinPlayers()) {
            this.startTimer(new LobbyTimer(this));
        } else if (gamestate == Gamestate.LOBBY && players < this.getMinPlayers()) {
            this.forcedStart = false;
            this.testRound = false;
            this.broadcast(Messages.error(Prefix.MLGWARS, "Der Countdown wurde abgebrochen, da zu wenige Spieler da sind"));
            this.startTimer(new IdleTimer(this));
        }
    }

    /**
     * Starts the round in ten seconds, even if the regular player minimum is not reached.
     */
    public void forceStart() {
        this.forceStart(false);
    }

    /**
     * Starts the round in ten seconds.
     *
     * @param test test round: starts with a single player
     */
    public void forceStart(boolean test) {
        this.forcedStart = true;
        this.testRound |= test;
        if (this.timers.current() instanceof LobbyTimer lobbyTimer) {
            lobbyTimer.shorten(LobbyTimer.LOCK_SECONDS);
        } else {
            this.startTimer(new LobbyTimer(this, LobbyTimer.LOCK_SECONDS));
        }
    }

    /**
     * Fixes the mode of the round (forced mode or result of the vote) - called once when the
     * countdown reaches its last ten seconds.
     */
    public void resolveGameType() {
        if (this.teamSize == 1) {
            ImplementedMode mode = this.forcedMode != null ? this.forcedMode : this.gameTypeVoteInventory.calculateMode();
            if (mode != ImplementedMode.NORMAL) {
                this.gameType.close();
                this.gameType = mode.create(this);
            }
        }
        this.gameType.setItemMultiplier(this.itemMultiplier);
        this.scoreboardHandler.updateMode();
    }

    public int getMinPlayers() {
        return this.forcedStart ? (this.testRound ? 1 : 2) : this.teamSize * 2;
    }

    public boolean isTestRound() {
        return this.testRound;
    }

    /** Called once the teams of the round are fixed */
    public void teamsFixed() {
        this.soloStart = this.testRound && this.data.getGameTeams().size() < 2;
    }

    /** @return {@code true} if this test round started with a single team (no win for being the last one) */
    public boolean isSoloStart() {
        return this.soloStart;
    }

    /** @return remaining seconds of the lobby countdown, the full countdown while waiting */
    public int getLobbyCountdown() {
        return this.timers.current() instanceof LobbyTimer lobbyTimer ? lobbyTimer.getCountdown() : LobbyTimer.DEFAULT_COUNTDOWN;
    }

    public int getTeamSize() {
        return this.teamSize;
    }

    public GameType getGameType() {
        return this.gameType;
    }

    public void setForcedMode(@Nullable ImplementedMode forcedMode) {
        this.forcedMode = forcedMode;
    }

    public void setItemMultiplier(int itemMultiplier) {
        this.itemMultiplier = itemMultiplier;
        this.gameType.setItemMultiplier(itemMultiplier);
    }

    // ---------------------------------------------------------------- positions

    public Location getLobbySpawn() {
        if (this.lobby != null) {
            return this.lobby.spawn();
        }
        return Objects.requireNonNull(this.world, "no world loaded").getSpawnLocation();
    }

    public Location getSpectatorSpawn() {
        Location spectator = this.data.getSpectatorSpawn();
        return spectator != null ? spectator : this.getLobbySpawn();
    }

    // ---------------------------------------------------------------- access

    public MlgWars getPlugin() {
        return this.plugin;
    }

    public Logger getLogger() {
        return this.plugin.getLogger();
    }

    public MiniMessage miniMessage() {
        return MiniMessage.miniMessage();
    }

    public net.kyori.adventure.text.Component prefix() {
        return Prefix.MLGWARS;
    }

    public Data getData() {
        return this.data;
    }

    public GamestateHandler getGamestateHandler() {
        return this.gamestateHandler;
    }

    public StatsService getStatsService() {
        return this.plugin.getStatsService();
    }

    public InventoryKitManager getInventoryKitManager() {
        return this.plugin.getInventoryKitManager();
    }

    public ScoreboardHandler getScoreboardHandler() {
        return this.scoreboardHandler;
    }

    public @Nullable TeamInventory getTeamInventory() {
        return this.teamInventory;
    }

    public @Nullable MapVote<GameMap> getMapVote() {
        return this.mapVote;
    }

    /** @return the forcemap inventory, {@code null} while the map is loading */
    public @Nullable ForcemapInventory getForcemapInventory() {
        return this.forcemapInventory;
    }

    public SpectatorInventory getSpectatorInventory() {
        return this.spectatorInventory;
    }

    public GameTypeVoteInventory getGameTypeVoteInventory() {
        return this.gameTypeVoteInventory;
    }
}
