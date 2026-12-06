package de.fel1x.teamcrimx.bingo;

import de.fel1x.teamcrimx.bingo.command.BackpackCommand;
import de.fel1x.teamcrimx.bingo.command.ItemsCommand;
import de.fel1x.teamcrimx.bingo.command.SetupCommand;
import de.fel1x.teamcrimx.bingo.command.SkipItemCommand;
import de.fel1x.teamcrimx.bingo.command.StartCommand;
import de.fel1x.teamcrimx.bingo.game.BingoGame;
import de.fel1x.teamcrimx.bingo.game.BingoPlayer;
import de.fel1x.teamcrimx.bingo.game.BingoSize;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.bingo.game.ItemTracker;
import de.fel1x.teamcrimx.bingo.inventory.Inventories;
import de.fel1x.teamcrimx.bingo.item.BingoCard;
import de.fel1x.teamcrimx.bingo.listener.BingoChatRules;
import de.fel1x.teamcrimx.bingo.listener.ConnectionListener;
import de.fel1x.teamcrimx.bingo.listener.GameListener;
import de.fel1x.teamcrimx.bingo.listener.InteractListener;
import de.fel1x.teamcrimx.bingo.listener.ProtectionListener;
import de.fel1x.teamcrimx.bingo.map.CardMaps;
import de.fel1x.teamcrimx.bingo.map.ItemTextures;
import de.fel1x.teamcrimx.bingo.scoreboard.ScoreboardHandler;
import de.fel1x.teamcrimx.bingo.settings.DifficultyVoting;
import de.fel1x.teamcrimx.bingo.settings.Setting;
import de.fel1x.teamcrimx.bingo.settings.Settings;
import de.fel1x.teamcrimx.bingo.stats.BingoStats;
import de.fel1x.teamcrimx.crimxpaper.game.GamePlayers;
import de.fel1x.teamcrimx.crimxpaper.game.SetupMode;
import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatListener;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsRepository;
import de.fel1x.teamcrimx.crimxpaper.game.timer.EndingTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimers;
import de.fel1x.teamcrimx.bingo.team.BingoTeam;
import de.fel1x.teamcrimx.bingo.timer.IdleTimer;
import de.fel1x.teamcrimx.bingo.timer.LobbyTimer;
import de.fel1x.teamcrimx.bingo.timer.PreGameTimer;
import de.fel1x.teamcrimx.bingo.timer.PreparingTimer;
import de.fel1x.teamcrimx.bingo.world.GameWorld;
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
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.CommandExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;

public final class Bingo extends JavaPlugin {

    public static final int CARD_SLOT = 8;

    private BingoSize size;
    private BingoGame game;
    private Settings settings;
    private DifficultyVoting voting;
    private StatsRepository statsService;
    private ItemTracker itemTracker;
    private ItemTextures textures;
    private CardMaps cardMaps;
    private ScoreboardHandler scoreboardHandler;
    private Inventories inventories;
    private WaitingLobby waitingLobby;
    private GameWorld gameWorld;

    private final GameTimers<Gamestate> timers = new GameTimers<>(Gamestate.PREPARING, this::publishServerState);
    private boolean lobbyLoaded;
    private boolean worldReady;
    private boolean inSetup;
    private boolean forcedStart;
    private String biomeName = "Wird generiert";

    @Override
    public void onEnable() {
        this.saveDefaultConfig();

        // started by an admin with /setupserver in the lobby: no rounds until /setup switches it off
        this.inSetup = SetupMode.isRequested();
        this.size = this.chooseSize();
        this.getLogger().info("Size: " + this.size.getName());

        this.game = new BingoGame(this.size);
        this.settings = new Settings();
        this.voting = new DifficultyVoting();
        this.statsService = BingoStats.createRepository();
        this.itemTracker = new ItemTracker(this);
        this.textures = new ItemTextures(this, this.getConfig().getBoolean("map.download-textures", true));
        this.textures.loadAsync();
        this.cardMaps = new CardMaps(this, this.textures);
        this.scoreboardHandler = new ScoreboardHandler(this);
        this.inventories = new Inventories(this);

        this.waitingLobby = new WaitingLobby(this, () -> this.statsService.getTop(3));
        this.lobbyLoaded = this.waitingLobby.load();

        // team prefixes replace the rank name tags on this server
        CrimxPaper.getInstance().getRankService().setNameTagsEnabled(false);

        Bukkit.getPluginManager().registerEvents(new ConnectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ProtectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GameListener(this), this);
        Bukkit.getPluginManager().registerEvents(new InteractListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GameChatListener(new BingoChatRules(this)), this);

        this.register("items", new ItemsCommand(this));
        this.register("backpack", new BackpackCommand(this));
        this.register("skipitem", new SkipItemCommand(this));
        this.register("stats", BingoStats.createCommand(this));
        this.register("start", new StartCommand(this));
        this.register("setup", new SetupCommand(this));

        this.startTimer(new PreparingTimer(this));
        this.publishServerState();
        this.prepareWorld();
    }

    @Override
    public void onDisable() {
        this.timers.stop();
        if (this.scoreboardHandler != null) {
            this.scoreboardHandler.closeAll();
        }
    }

    private void register(String name, CommandExecutor executor) {
        Objects.requireNonNull(this.getCommand(name), name).setExecutor(executor);
        if (executor instanceof org.bukkit.command.TabCompleter completer) {
            Objects.requireNonNull(this.getCommand(name), name).setTabCompleter(completer);
        }
    }

    /**
     * The lobby requests a size with the start property "size"; otherwise the configured default is used.
     */
    private BingoSize chooseSize() {
        Object requested = CrimxAPI.get().network().getStartProperties().get("size");
        BingoSize size = BingoSize.byName(requested != null ? requested.toString() : null);
        if (size == null) {
            size = BingoSize.byName(this.getConfig().getString("default-size", "4x2"));
        }
        return size != null ? size : BingoSize.SIZE_4x2;
    }

    private void prepareWorld() {
        this.gameWorld = new GameWorld(this, Objects.requireNonNull(this.getConfig().getConfigurationSection("world")));
        try {
            this.gameWorld.createAndPregenerate().whenComplete((world, throwable) -> Tasks.sync(() -> {
                if (throwable != null) {
                    this.getLogger().log(Level.SEVERE, "The game world could not be generated", throwable);
                    return;
                }
                this.worldReady = true;
                this.biomeName = this.gameWorld.getCenterBiomeName();
                this.scoreboardHandler.updateLobbyInfo();
                this.startTimer(new IdleTimer(this));
                this.publishServerState();
            }));
        } catch (RuntimeException exception) {
            this.getLogger().log(Level.SEVERE, "The game world could not be created", exception);
        }
    }

    // ---------------------------------------------------------------- cloud

    /**
     * Tells the network whether players can be sent here: only while the server waits for players.
     * The lobby reads "size" to find servers for its quick join.
     */
    public void publishServerState() {
        boolean joinable = this.isPlayable() && this.getGamestate().isLobbyPhase();
        Bukkit.motd(Component.text(this.biomeName));
        CrimxAPI.get().network().publishServerState(this.biomeName + " " + this.size.getName(),
                joinable ? this.size.getSlots() : this.size.getSlots() + 20, joinable, Map.of("size", this.size.getName()));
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
        if (this.getGamestate() == Gamestate.IDLE && players >= this.getMinPlayers()) {
            this.startTimer(new LobbyTimer(this, LobbyTimer.DEFAULT_COUNTDOWN));
        } else if (this.getGamestate() == Gamestate.LOBBY && players < this.getMinPlayers()) {
            this.forcedStart = false;
            Bukkit.broadcast(Messages.error(Prefix.BINGO, "Der Countdown wurde abgebrochen, da zu wenige Spieler online sind"));
            this.startTimer(new IdleTimer(this));
        }
    }

    public void forceStart() {
        this.forcedStart = true;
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

        Titles.send(Bukkit.getServer(), Component.text(card.getDifficulty().getDisplayName(), card.getDifficulty().getColor()),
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
        List<Location> spawns = this.gameWorld.createTeamSpawns(teams.size());
        for (int i = 0; i < teams.size(); i++) {
            BingoTeam team = teams.get(i);
            Location spawn = spawns.get(i);
            for (Player player : team.getMembers()) {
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
        Tasks.async(() -> this.statsService.increment(player.getUniqueId(), BingoStats.GAMES_PLAYED));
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
     * Ends the round if only one team is left (everybody else left the server).
     */
    public void checkRemainingTeams() {
        if (!this.getGamestate().isRunning()) {
            return;
        }
        List<BingoTeam> remaining = this.game.getActiveTeams().stream()
                .filter(team -> team.getMembers().stream().anyMatch(this.game::isPlaying)).toList();
        if (remaining.isEmpty()) {
            this.finish(null);
        } else if (remaining.size() == 1 && this.size.getTeams() > 1) {
            this.finish(remaining.getFirst());
        }
    }

    public void finish(@Nullable BingoTeam winner) {
        if (this.getGamestate() == Gamestate.ENDING) {
            return;
        }
        int winCoins = this.getConfig().getInt("coins.win", 100);

        if (winner != null) {
            Bukkit.broadcast(Messages.info(Prefix.BINGO, winner.getDisplayName(), " ",
                    Component.text("(", NamedTextColor.DARK_GRAY),
                    Component.join(JoinConfiguration.commas(true), winner.getMembers().stream().map(Player::displayName).toList()),
                    Component.text(")", NamedTextColor.DARK_GRAY), " hat die Runde gewonnen"));
            for (Player player : winner.getMembers()) {
                UUID uniqueId = player.getUniqueId();
                Tasks.async(() -> {
                    this.statsService.increment(uniqueId, BingoStats.GAMES_WON);
                    CrimxAPI.get().coins().add(uniqueId, winCoins);
                });
                player.sendMessage(Messages.info(Prefix.BINGO, "Du hast gewonnen ",
                        Messages.text("(+" + winCoins + " Coins)", NamedTextColor.GREEN)));
            }
        }

        Component title = winner != null ? winner.getDisplayName() : Component.text("Niemand", NamedTextColor.RED);
        Location lobby = this.waitingLobby.getSpawn();
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.resetPlayer(player);
            player.setGameMode(GameMode.ADVENTURE);
            if (lobby != null) {
                player.teleportAsync(lobby);
            }
            player.playSound(player.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 0.5f);
        }
        Titles.send(Bukkit.getServer(), title, Component.text("hat das Spiel gewonnen", NamedTextColor.GRAY), 10, 50, 10);

        this.scoreboardHandler.endGame();
        this.startTimer(new EndingTimer<>(this, Gamestate.ENDING, Prefix.BINGO, this.getConfig().getString("lobby-task", "Lobby")));

        if (winner != null) {
            // the animation needs the winners at their final position
            Bukkit.getScheduler().runTaskLater(this, () -> winner.getMembers().stream().filter(Player::isOnline)
                    .forEach(CrimxPaper.getInstance().getCosmeticManager()::playWinAnimation), 20L);
        }
    }

    /**
     * Turns a player who joined during a round (or left the game) into a spectator.
     */
    public void makeSpectator(Player player) {
        this.game.getPlayers().remove(player);
        if (!this.game.getSpectators().contains(player)) {
            this.game.getSpectators().add(player);
        }
        this.resetPlayer(player);
        player.setGameMode(GameMode.SPECTATOR);
        World world = this.gameWorld.getWorld();
        if (world != null) {
            player.teleportAsync(world.getSpawnLocation());
        }
    }

    public void resetPlayer(Player player) {
        GamePlayers.reset(player);
    }

    // ---------------------------------------------------------------- state

    public boolean isPlayable() {
        return this.lobbyLoaded && this.worldReady && !this.inSetup;
    }

    public boolean isInSetup() {
        return this.inSetup;
    }

    public void setInSetup(boolean inSetup) {
        this.inSetup = inSetup;
        if (this.getGamestate().isLobbyPhase()) {
            this.startTimer(new IdleTimer(this));
            this.checkLobbyState();
        }
        this.publishServerState();
    }

    public int getMinPlayers() {
        return this.forcedStart ? 2 : Math.min(this.size.getMinPlayers(), this.size.getSlots());
    }

    /** @return remaining seconds of the lobby countdown, the full countdown while waiting */
    public int getLobbyCountdown() {
        return this.timers.current() instanceof LobbyTimer lobbyTimer ? lobbyTimer.getCountdown() : LobbyTimer.DEFAULT_COUNTDOWN;
    }

    public boolean isLocked() {
        return !this.getGamestate().isLobbyPhase() || this.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS;
    }

    public String getBiomeName() {
        return this.biomeName;
    }

    public @Nullable BingoPlayer getPlayer(Player player) {
        return this.game.get(player);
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

    public StatsRepository getStatsService() {
        return this.statsService;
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

    public WaitingLobby getWaitingLobby() {
        return this.waitingLobby;
    }

    public GameWorld getGameWorld() {
        return this.gameWorld;
    }
}
