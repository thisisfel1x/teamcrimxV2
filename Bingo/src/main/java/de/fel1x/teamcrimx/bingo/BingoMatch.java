package de.fel1x.teamcrimx.bingo;

import de.fel1x.teamcrimx.bingo.game.BingoGame;
import de.fel1x.teamcrimx.bingo.game.BingoPlayer;
import de.fel1x.teamcrimx.bingo.game.BingoSize;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.bingo.game.ItemTracker;
import de.fel1x.teamcrimx.bingo.inventory.Inventories;
import de.fel1x.teamcrimx.bingo.item.BingoCard;
import de.fel1x.teamcrimx.bingo.map.CardMaps;
import de.fel1x.teamcrimx.bingo.scoreboard.ScoreboardHandler;
import de.fel1x.teamcrimx.bingo.settings.DifficultyVoting;
import de.fel1x.teamcrimx.bingo.settings.Setting;
import de.fel1x.teamcrimx.bingo.settings.Settings;
import de.fel1x.teamcrimx.bingo.stats.BingoStats;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import de.fel1x.teamcrimx.bingo.timer.IdleTimer;
import de.fel1x.teamcrimx.bingo.timer.InGameTimer;
import de.fel1x.teamcrimx.bingo.timer.LobbyTimer;
import de.fel1x.teamcrimx.bingo.timer.PreGameTimer;
import de.fel1x.teamcrimx.bingo.world.GameWorld;
import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.match.MatchRole;
import de.fel1x.teamcrimx.crimxapi.match.MatchState;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.game.TestRound;
import de.fel1x.teamcrimx.crimxpaper.game.GamePlayers;
import de.fel1x.teamcrimx.crimxpaper.game.match.GameMatch;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchContext;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchEndingTimer;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchLobbies;
import de.fel1x.teamcrimx.crimxpaper.game.match.MatchLobbies.MatchLobby;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimers;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * One Bingo round. A server runs several of them; each has its own waiting lobby (a copy of the
 * lobby world), its own generated world, teams, card, settings, voting and timers.
 * <p>
 * The size comes from the {@code size} property of the match (quick join variant
 * {@code bingo-<size>}), otherwise from {@code default-size}. Players wait in the lobby while the
 * world is generated; the countdown starts once it is ready. Who leaves a running round can come
 * back into their team, with their inventory.
 */
public final class BingoMatch extends GameMatch {

    public static final int CARD_SLOT = 8;
    public static final int SLOT_TEAMS = 0;
    public static final int SLOT_VOTING = 1;
    public static final int SLOT_SETTINGS = 8;

    private static final ItemStack TEAMS = new ItemBuilder(Material.CHEST_MINECART)
            .setName(Messages.itemName("Wähle dein Team", NamedTextColor.GREEN)).toItemStack();
    private static final ItemStack VOTING = new ItemBuilder(Material.PAPER)
            .setName(Messages.itemName("Schwierigkeit", NamedTextColor.YELLOW)).toItemStack();
    private static final ItemStack SETTINGS = new ItemBuilder(Material.REPEATER)
            .setName(Messages.itemName("Einstellungen", NamedTextColor.RED)).toItemStack();
    private static final Sound ROUND_END_SOUND = Sound.sound(org.bukkit.Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, Sound.Source.MASTER, 1f, 0.5f);

    private final Bingo plugin;
    private final BingoSize size;
    private final BingoGame game;
    private final Settings settings = new Settings();
    private final DifficultyVoting voting = new DifficultyVoting();
    private final ItemTracker itemTracker;
    private final CardMaps cardMaps;
    private final ScoreboardHandler scoreboardHandler;
    private final Inventories inventories;
    private final GameTimers<Gamestate> timers;
    private final GameWorld gameWorld;
    /** everybody who started the round in a team - they may come back */
    private final Set<UUID> participants = new HashSet<>();
    /** inventories of players who left the running round */
    private final Map<UUID, ItemStack[]> savedInventories = new HashMap<>();
    /** team id -> spawn of the team on the map */
    private final Map<Integer, Location> teamSpawns = new HashMap<>();

    private @Nullable MatchLobby lobby;
    private @Nullable BukkitTask progressTask;
    private boolean worldReady;
    private boolean forcedStart;
    /** started with /start test or as test round from the lobby: one player is enough */
    private boolean testRound;
    /** a test round that started with a single team: being the last team left is no win */
    private boolean soloStart;
    private String biomeName = "Wird generiert";

    public BingoMatch(Bingo plugin, MatchContext context) {
        super(context);
        this.plugin = plugin;
        BingoSize requested = BingoSize.byName(context.spec().stringProperty("size"));
        this.size = requested != null ? requested : plugin.getDefaultSize();
        this.game = new BingoGame(this.size);
        this.itemTracker = new ItemTracker(this);
        this.cardMaps = new CardMaps(plugin, plugin.getTextures(), plugin.getMapPool());
        this.scoreboardHandler = new ScoreboardHandler(this);
        this.inventories = new Inventories(this);
        this.timers = new GameTimers<>(Gamestate.PREPARING, this::syncState);
        this.gameWorld = new GameWorld(plugin, plugin.getWorldConfig(), MatchLobbies.worldName(this, "world"), this::addWorld);
    }

    // ---------------------------------------------------------------- loading

    @Override
    protected CompletableFuture<Void> load() {
        return this.plugin.getLobbies().create(this).thenAccept(lobby -> {
            this.lobby = lobby;
            this.startTimer(new IdleTimer(this));
            this.generateWorld();
        });
    }

    // players wait in the lobby meanwhile; the sidebar shows the progress
    private void generateWorld() {
        this.progressTask = this.tasks().timer(this.scoreboardHandler::updateLobbyInfo, 40L, 40L);
        this.plugin.getWorldQueue().submit(this.gameWorld).whenComplete((world, throwable) -> {
            if (this.isClosed()) {
                return;
            }
            if (this.progressTask != null) {
                this.progressTask.cancel();
                this.progressTask = null;
            }
            if (throwable != null) {
                this.plugin.getLogger().log(Level.SEVERE, "The world of match " + this.id() + " could not be generated", throwable);
                this.broadcast(Messages.error(Prefix.BINGO, "Die Welt konnte nicht erstellt werden"));
                this.close();
                return;
            }
            this.worldReady = true;
            this.biomeName = this.gameWorld.getCenterBiomeName();
            this.scoreboardHandler.updateLobbyInfo();
            this.broadcast(Messages.success(Prefix.BINGO, "Die Welt ist fertig ", Messages.text("(" + this.biomeName + ")", NamedTextColor.DARK_GRAY)));
            this.changed();
            this.checkLobbyState();
        });
    }

    // ---------------------------------------------------------------- players

    @Override
    protected void onJoin(Player player, MatchRole role, boolean rejoin) {
        BingoPlayer previous = this.game.get(player);
        boolean back = rejoin && this.getGamestate().isRunning() && previous != null && previous.getTeam() != null;
        BingoPlayer bingoPlayer = back ? this.game.rejoin(player) : this.game.join(player);
        UUID uniqueId = player.getUniqueId();
        String name = player.getName();
        Tasks.async(() -> this.plugin.getStatsService().load(uniqueId, name), bingoPlayer::setStats);
        this.resetPlayer(player);
        this.scoreboardHandler.handleJoin(player);

        if (back) {
            this.rejoin(player, Objects.requireNonNull(bingoPlayer.getTeam()));
            return;
        }
        if (role == MatchRole.PLAY && this.getGamestate().isLobbyPhase()) {
            this.game.getPlayers().add(player);
            player.setGameMode(GameMode.ADVENTURE);
            player.getInventory().setItem(SLOT_TEAMS, TEAMS);
            player.getInventory().setItem(SLOT_VOTING, VOTING);
            if (player.hasPermission("bingo.settings")) {
                player.getInventory().setItem(SLOT_SETTINGS, SETTINGS);
            }
            player.teleport(this.getLobbySpawn());
            this.broadcast(GamePlayers.joinMessage(player));
            this.scoreboardHandler.updatePlayers();
            this.checkLobbyState();
            return;
        }
        this.makeSpectator(player);
        if (this.getTimer() instanceof InGameTimer inGameTimer) {
            inGameTimer.addViewer(player);
        }
    }

    // back into the team, with the inventory of the moment they left
    private void rejoin(Player player, BingoTeam team) {
        if (!this.game.getPlayers().contains(player)) {
            this.game.getPlayers().add(player);
        }
        player.setGameMode(GameMode.SURVIVAL);
        ItemStack[] inventory = this.savedInventories.remove(player.getUniqueId());
        if (inventory != null) {
            player.getInventory().setContents(inventory);
        } else {
            ItemStack card = this.cardMaps.getItem(team);
            if (card != null) {
                player.getInventory().setItem(CARD_SLOT, card);
            }
        }
        Location spawn = this.teamSpawns.get(team.getId());
        World world = this.gameWorld.getWorld();
        if (spawn != null) {
            player.teleport(spawn);
        } else if (world != null) {
            player.teleport(world.getSpawnLocation());
        }
        this.scoreboardHandler.setTeam(player, team);
        this.broadcast(GamePlayers.joinMessage(player));
        player.sendMessage(Messages.info(Prefix.BINGO, "Du spielst wieder in ", team.getDisplayName()));
        if (this.getTimer() instanceof InGameTimer inGameTimer) {
            inGameTimer.addViewer(player);
        }
    }

    @Override
    protected boolean canRejoin(UUID uniqueId) {
        return this.getGamestate().isRunning() && this.participants.contains(uniqueId);
    }

    @Override
    protected void onQuit(Player player) {
        BingoPlayer bingoPlayer = this.game.get(player);
        boolean playing = this.game.isPlaying(player);
        BingoTeam team = bingoPlayer != null ? bingoPlayer.getTeam() : null;
        if (playing) {
            this.broadcast(GamePlayers.quitMessage(player));
        }
        this.inventories.removeVote(player);
        this.scoreboardHandler.handleQuit(player);
        if (this.getTimer() instanceof InGameTimer inGameTimer) {
            inGameTimer.removeViewer(player);
        }

        if (this.getGamestate().isLobbyPhase() || this.getGamestate() == Gamestate.PREPARING) {
            // the team slot is free again
            this.game.quit(player);
            if (team != null) {
                this.inventories.updateTeam(team);
            }
            this.scoreboardHandler.updatePlayers();
            this.checkLobbyState();
            return;
        }
        // during a round the player stays in the team (the team keeps what it found)
        if (playing && this.getGamestate().isRunning()) {
            ItemStack[] contents = player.getInventory().getContents();
            ItemStack[] copy = new ItemStack[contents.length];
            for (int slot = 0; slot < contents.length; slot++) {
                copy[slot] = contents[slot] != null ? contents[slot].clone() : null;
            }
            this.savedInventories.put(player.getUniqueId(), copy);
        }
        if (team == null) {
            this.game.quit(player);
        } else {
            this.game.getPlayers().remove(player);
            this.game.getSpectators().remove(player);
        }
        this.checkRemainingTeams();
    }

    @Override
    protected void onClose() {
        this.timers.stop();
        this.plugin.getWorldQueue().cancel(this.gameWorld);
        this.cardMaps.release();
        this.scoreboardHandler.closeAll();
        if (this.lobby != null) {
            this.lobby.close();
        }
    }

    @Override
    public int maxPlayers() {
        return this.size.getSlots();
    }

    @Override
    public @Nullable String mapName() {
        return this.biomeName;
    }

    @Override
    public String motd() {
        return this.biomeName;
    }

    @Override
    public Map<String, Object> properties() {
        return Map.of("size", this.size.getName());
    }

    private void syncState() {
        this.setState(switch (this.timers.state()) {
            case PREPARING -> MatchState.LOADING;
            case IDLE, LOBBY -> MatchState.WAITING;
            case PREGAME, INGAME -> MatchState.RUNNING;
            case ENDING -> MatchState.ENDING;
        });
    }

    // ---------------------------------------------------------------- game flow

    public void startTimer(GameTimer<?, Gamestate> next) {
        this.timers.start(next);
    }

    public @Nullable GameTimer<?, Gamestate> getTimer() {
        return this.timers.current();
    }

    public Gamestate getGamestate() {
        return this.timers.state();
    }

    public void checkLobbyState() {
        if (!this.isPlayable()) {
            return;
        }
        int players = this.game.getPlayers().size();
        // test round from the lobby: starts as soon as the admin is there
        if (players > 0 && !this.forcedStart && this.getGamestate().isLobbyPhase() && TestRound.isRequested(this.properties())) {
            this.forceStart(true);
        }
        if (this.getGamestate() == Gamestate.IDLE && players >= this.getMinPlayers()) {
            this.startTimer(new LobbyTimer(this, LobbyTimer.DEFAULT_COUNTDOWN));
        } else if (this.getGamestate() == Gamestate.LOBBY && players < this.getMinPlayers()) {
            this.forcedStart = false;
            this.testRound = false;
            this.broadcast(Messages.error(Prefix.BINGO, "Der Countdown wurde abgebrochen, da zu wenige Spieler online sind"));
            this.startTimer(new IdleTimer(this));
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
            lobbyTimer.shorten(LobbyTimer.LOCK_SECONDS);
        } else {
            this.startTimer(new LobbyTimer(this, LobbyTimer.LOCK_SECONDS));
        }
    }

    /**
     * Fixes the difficulty and creates the card (ten seconds before the start).
     */
    public void createCard() {
        BingoCard card = new BingoCard(this.voting.getResult());
        this.game.setCard(card);
        World world = Objects.requireNonNull(this.gameWorld.getWorld());
        this.cardMaps.create(world, this.game.getTeams(), card);
        Titles.send(this.audience(), Component.text(card.getDifficulty().getDisplayName(), card.getDifficulty().getColor()),
                Component.text("Ausgewählte Schwierigkeit", NamedTextColor.GRAY), 10, 60, 10);
    }

    /**
     * Puts everybody into a team and onto the map.
     */
    public void startRound() {
        World world = Objects.requireNonNull(this.gameWorld.getWorld());
        if (this.game.getCard() == null) {
            this.createCard();
        }
        this.game.assignMissingTeams();
        world.setGameRule(GameRules.ADVANCE_TIME, this.settings.isEnabled(Setting.DAYLIGHT_CYCLE));
        world.setGameRule(GameRules.SPAWN_MOBS, this.settings.isEnabled(Setting.MOB_SPAWNING));
        if (this.settings.isEnabled(Setting.RANDOMIZER) || this.settings.isEnabled(Setting.CRAFT_RANDOMIZER)) {
            this.game.shuffleRandomizer();
        }
        List<BingoTeam> teams = this.game.getActiveTeams();
        this.soloStart = this.testRound && teams.size() < 2;
        List<Location> spawns = this.gameWorld.createTeamSpawns(teams.size());
        for (int i = 0; i < teams.size(); i++) {
            BingoTeam team = teams.get(i);
            Location spawn = spawns.get(i);
            this.teamSpawns.put(team.getId(), spawn);
            for (Player player : team.getMembers()) {
                this.participants.add(player.getUniqueId());
                this.prepareForRound(player, team);
                player.teleportAsync(spawn);
            }
        }
        this.scoreboardHandler.startGame();
        this.startTimer(new PreGameTimer(this));
    }

    private void prepareForRound(Player player, BingoTeam team) {
        player.closeInventory();
        this.resetPlayer(player);
        player.setGameMode(GameMode.SURVIVAL);
        ItemStack card = this.cardMaps.getItem(team);
        if (card != null) {
            player.getInventory().setItem(CARD_SLOT, card);
        }
        player.sendMessage(Messages.info(Prefix.BINGO, "Du spielst in ", team.getDisplayName()));
        CrimxPaper.getInstance().getCosmeticManager().stopActive(player);
        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> this.plugin.getStatsService().increment(uniqueId, BingoStats.GAMES_PLAYED));
    }

    /**
     * Called by the {@link ItemTracker} after a team found an item.
     */
    public void onItemFound(BingoTeam team) {
        this.cardMaps.refresh(team);
        this.scoreboardHandler.updateTeams();
        if (team.hasFoundAll()) {
            this.finish(team);
        }
    }

    /**
     * Ends the round if only one team is left (everybody else left the match).
     */
    public void checkRemainingTeams() {
        if (!this.getGamestate().isRunning()) {
            return;
        }
        List<BingoTeam> remaining = this.game.getActiveTeams().stream()
                .filter(team -> team.getMembers().stream().anyMatch(this.game::isPlaying)).toList();
        if (remaining.isEmpty()) {
            this.finish(null);
        } else if (remaining.size() == 1 && this.size.getTeams() > 1 && !this.soloStart) {
            this.finish(remaining.getFirst());
        }
    }

    public void finish(@Nullable BingoTeam winner) {
        if (this.getGamestate() == Gamestate.ENDING) {
            return;
        }
        int winCoins = this.plugin.getConfig().getInt("coins.win", 100);
        List<Player> winners = winner != null ? winner.getMembers().stream().filter(this::contains).toList() : List.of();
        if (winner != null) {
            this.broadcast(Messages.info(Prefix.BINGO, winner.getDisplayName(), " ",
                    Component.text("(", NamedTextColor.DARK_GRAY),
                    Component.join(JoinConfiguration.commas(true), winners.stream().map(Player::displayName).toList()),
                    Component.text(")", NamedTextColor.DARK_GRAY), " hat die Runde gewonnen"));
            for (Player player : winners) {
                UUID uniqueId = player.getUniqueId();
                Tasks.async(() -> {
                    this.plugin.getStatsService().increment(uniqueId, BingoStats.GAMES_WON);
                    CrimxAPI.get().coins().add(uniqueId, winCoins);
                });
            }
            Audience.audience(winners).sendMessage(Messages.info(Prefix.BINGO, "Du hast gewonnen ",
                    Messages.text("(+" + winCoins + " Coins)", NamedTextColor.GREEN)));
        }
        Component title = winner != null ? winner.getDisplayName() : Component.text("Niemand", NamedTextColor.RED);
        Location lobbySpawn = this.getLobbySpawn();
        for (Player player : this.members()) {
            this.resetPlayer(player);
            player.setGameMode(GameMode.ADVENTURE);
            player.teleportAsync(lobbySpawn);
        }
        this.savedInventories.clear();
        this.audience().playSound(ROUND_END_SOUND, Sound.Emitter.self());
        Titles.send(this.audience(), title, Component.text("hat das Spiel gewonnen", NamedTextColor.GRAY), 10, 50, 10);
        this.scoreboardHandler.endGame();
        this.startTimer(new MatchEndingTimer<>(this, Gamestate.ENDING, Prefix.BINGO));
        if (!winners.isEmpty()) {
            // the animation needs the winners at their final position
            this.tasks().later(() -> winners.stream().filter(this::contains)
                    .forEach(CrimxPaper.getInstance().getCosmeticManager()::playWinAnimation), 20L);
        }
    }

    /**
     * Turns a player who joined during a round into a spectator.
     */
    public void makeSpectator(Player player) {
        this.game.getPlayers().remove(player);
        if (!this.game.getSpectators().contains(player)) {
            this.game.getSpectators().add(player);
        }
        this.setRole(player, MatchRole.SPECTATE);
        this.resetPlayer(player);
        player.setGameMode(GameMode.SPECTATOR);
        World world = this.gameWorld.getWorld();
        player.teleportAsync(world != null && this.worldReady ? world.getSpawnLocation() : this.getLobbySpawn());
    }

    public void resetPlayer(Player player) {
        GamePlayers.reset(player);
    }

    /** @return the members of the team who are in this match */
    public Audience teamAudience(BingoTeam team) {
        return Audience.audience(team.getMembers().stream().filter(this::contains).toList());
    }

    // ---------------------------------------------------------------- state

    /** @return {@code true} once the lobby and the world are ready */
    public boolean isPlayable() {
        return this.lobby != null && this.worldReady;
    }

    public int getMinPlayers() {
        return this.forcedStart ? (this.testRound ? 1 : 2) : Math.min(this.size.getMinPlayers(), this.size.getSlots());
    }

    public boolean isTestRound() {
        return this.testRound;
    }

    /** @return remaining seconds of the lobby countdown, the full countdown while waiting */
    public int getLobbyCountdown() {
        return this.timers.current() instanceof LobbyTimer lobbyTimer ? lobbyTimer.getCountdown() : LobbyTimer.DEFAULT_COUNTDOWN;
    }

    public boolean isLocked() {
        return !this.getGamestate().isLobbyPhase() || this.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS;
    }

    /**
     * @return the biome in the middle of the map, while generating the progress or the place in the queue
     */
    public String getBiomeName() {
        if (this.worldReady) {
            return this.biomeName;
        }
        int position = this.plugin.getWorldQueue().position(this.gameWorld);
        if (position > 0) {
            return "Warteschlange (" + position + ")";
        }
        return position == 0 ? "Wird generiert (" + this.gameWorld.getProgress() + "%)" : this.biomeName;
    }

    public Location getLobbySpawn() {
        return this.lobby != null ? this.lobby.spawn() : Bukkit.getWorlds().getFirst().getSpawnLocation();
    }

    /** @return where players respawn during the round without bed or anchor */
    public @Nullable Location getRespawnLocation() {
        World world = this.gameWorld.getWorld();
        return world != null && this.worldReady ? world.getSpawnLocation() : null;
    }

    public @Nullable BingoPlayer getPlayer(Player player) {
        return this.game.get(player);
    }

    public Bingo getPlugin() {
        return this.plugin;
    }

    public BingoSize getSize() {
        return this.size;
    }

    public BingoGame getGame() {
        return this.game;
    }

    public Settings getSettings() {
        return this.settings;
    }

    public DifficultyVoting getVoting() {
        return this.voting;
    }

    public ItemTracker getItemTracker() {
        return this.itemTracker;
    }

    public CardMaps getCardMaps() {
        return this.cardMaps;
    }

    public ScoreboardHandler getScoreboardHandler() {
        return this.scoreboardHandler;
    }

    public Inventories getInventories() {
        return this.inventories;
    }

    public GameWorld getGameWorld() {
        return this.gameWorld;
    }
}
