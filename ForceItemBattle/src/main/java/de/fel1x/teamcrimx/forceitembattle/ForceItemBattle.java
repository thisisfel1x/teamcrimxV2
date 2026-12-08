package de.fel1x.teamcrimx.forceitembattle;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.game.TestRound;
import de.fel1x.teamcrimx.crimxpaper.game.GamePlayers;
import de.fel1x.teamcrimx.crimxpaper.game.SetupMode;
import de.fel1x.teamcrimx.crimxpaper.game.WaitingLobby;
import de.fel1x.teamcrimx.crimxpaper.game.chat.GameChatListener;
import de.fel1x.teamcrimx.crimxpaper.game.stats.StatsRepository;
import de.fel1x.teamcrimx.crimxpaper.game.team.PartyTeams;
import de.fel1x.teamcrimx.crimxpaper.game.timer.EndingTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimers;
import de.fel1x.teamcrimx.crimxpaper.game.vote.Voting;
import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import de.fel1x.teamcrimx.crimxpaper.utils.ItemBuilder;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.forceitembattle.command.BackpackCommand;
import de.fel1x.teamcrimx.forceitembattle.command.ExecutorCommand;
import de.fel1x.teamcrimx.forceitembattle.command.RecipeCommand;
import de.fel1x.teamcrimx.forceitembattle.command.SetupCommand;
import de.fel1x.teamcrimx.forceitembattle.command.SpawnCommand;
import de.fel1x.teamcrimx.forceitembattle.command.StartCommand;
import de.fel1x.teamcrimx.forceitembattle.command.TopCommand;
import de.fel1x.teamcrimx.forceitembattle.game.FibGame;
import de.fel1x.teamcrimx.forceitembattle.game.FibPlayer;
import de.fel1x.teamcrimx.forceitembattle.game.GameSize;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import de.fel1x.teamcrimx.forceitembattle.game.ItemTracker;
import de.fel1x.teamcrimx.forceitembattle.inventory.Inventories;
import de.fel1x.teamcrimx.forceitembattle.item.IconManager;
import de.fel1x.teamcrimx.forceitembattle.item.ItemPool;
import de.fel1x.teamcrimx.forceitembattle.item.ResourcePack;
import de.fel1x.teamcrimx.forceitembattle.listener.ConnectionListener;
import de.fel1x.teamcrimx.forceitembattle.listener.FibChatRules;
import de.fel1x.teamcrimx.forceitembattle.listener.GameListener;
import de.fel1x.teamcrimx.forceitembattle.listener.InteractListener;
import de.fel1x.teamcrimx.forceitembattle.listener.ProtectionListener;
import de.fel1x.teamcrimx.forceitembattle.scoreboard.ScoreboardHandler;
import de.fel1x.teamcrimx.forceitembattle.settings.Setting;
import de.fel1x.teamcrimx.forceitembattle.settings.Settings;
import de.fel1x.teamcrimx.forceitembattle.stats.FibStats;
import de.fel1x.teamcrimx.forceitembattle.team.FibTeam;
import de.fel1x.teamcrimx.forceitembattle.timer.IdleTimer;
import de.fel1x.teamcrimx.forceitembattle.timer.InGameTimer;
import de.fel1x.teamcrimx.forceitembattle.timer.LobbyTimer;
import de.fel1x.teamcrimx.forceitembattle.timer.PreGameTimer;
import de.fel1x.teamcrimx.forceitembattle.timer.ResultsTimer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * ForceItemBattle: every team gets its own random order of items and has to find as many of them as possible
 * before the time runs out. The ranking is revealed at the end, team by team.
 * <p>
 * The round is played in the main world of the server (with its Nether and End); the waiting lobby is a world
 * of its own ({@code spawns.yml}).
 */
public final class ForceItemBattle extends JavaPlugin {

    public static final int MAX_JOKERS = 64;

    private GameSize size;
    private FibGame game;
    private Settings settings;
    private Voting<Integer> durationVoting;
    private StatsRepository statsService;
    private ItemPool itemPool;
    private ResourcePack resourcePack;
    private IconManager iconManager;
    private ItemTracker itemTracker;
    private ScoreboardHandler scoreboardHandler;
    private Inventories inventories;
    private PartyTeams<FibTeam> partyTeams;
    private WaitingLobby waitingLobby;

    private final GameTimers<Gamestate> timers = new GameTimers<>(Gamestate.IDLE, this::publishServerState);
    private final List<Reward> rewards = new ArrayList<>();
    private boolean lobbyLoaded;
    private boolean inSetup;
    private boolean forcedStart;
    /** the server was started as test round from the lobby (start property "test") */
    private boolean testRequested;
    private int durationMinutes;

    /** Coins and placement of a team member, announced after the results */
    private record Reward(UUID uniqueId, int coins, int items, int rank) {
    }

    @Override
    public void onEnable() {
        this.saveDefaultConfig();

        // started by an admin with /setupserver in the lobby: no rounds until /setup switches it off
        this.inSetup = SetupMode.isRequested();
        this.size = this.chooseSize();
        this.getLogger().info("Size: " + this.size.getName());

        this.game = new FibGame(this.size);
        this.settings = new Settings();
        this.durationVoting = this.createDurationVoting();
        this.statsService = FibStats.createRepository();
        this.itemPool = new ItemPool(this.getConfig().getStringList("items.additional-banned"), this.getLogger());
        this.resourcePack = new ResourcePack(this.getConfig().getConfigurationSection("resource-pack"), this.getLogger());
        this.iconManager = new IconManager(this, this.resourcePack.isEnabled(), this.itemPool);
        this.itemTracker = new ItemTracker(this);
        this.scoreboardHandler = new ScoreboardHandler(this);
        this.inventories = new Inventories(this);
        this.partyTeams = this.createPartyTeams();

        this.waitingLobby = new WaitingLobby(this, () -> this.statsService.getTop(3));
        this.lobbyLoaded = this.waitingLobby.load();
        this.prepareGameWorlds();

        // team prefixes replace the rank name tags on this server
        CrimxPaper.getInstance().getRankService().setNameTagsEnabled(false);

        Bukkit.getPluginManager().registerEvents(new ConnectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ProtectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GameListener(this), this);
        Bukkit.getPluginManager().registerEvents(new InteractListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GameChatListener(new FibChatRules(this)), this);

        // a paper plugin has no commands section in its plugin.yml - the executors are registered here
        this.register("backpack", "Öffnet den Backpack deines Teams", List.of("bp"), new BackpackCommand(this), null);
        this.register("itemrecipe", "Zeigt das Rezept des gesuchten Items", List.of("recipe"), new RecipeCommand(this), null);
        this.register("spawn", "Teleportiert dich zum Spawn der Spielwelt", List.of(), new SpawnCommand(this), null);
        this.register("top", "Teleportiert dich an die Oberfläche", List.of(), new TopCommand(this), null);
        this.register("stats", "Zeigt Statistiken", List.of(), FibStats.createCommand(this), null);
        this.register("start", "Verkürzt den Countdown", List.of(), new StartCommand(this), "forceitembattle.start");
        this.register("setup", "Richtet die Wartelobby ein", List.of(), new SetupCommand(this), "forceitembattle.setup");

        this.startTimer(new IdleTimer(this));
        this.publishServerState();
    }

    @Override
    public void onDisable() {
        this.timers.stop();
        if (this.game != null) {
            this.game.getPlayers().forEach(FibPlayer::removeItem);
        }
        if (this.scoreboardHandler != null) {
            this.scoreboardHandler.closeAll();
        }
    }

    private void register(String label, String description, List<String> aliases,
                          org.bukkit.command.TabExecutor executor, @Nullable String permission) {
        this.registerCommand(label, description, aliases, new ExecutorCommand(label, executor, permission));
    }

    /**
     * The lobby requests a size with the start property "size" (also custom sizes of admins); otherwise the
     * configured default is used.
     */
    private GameSize chooseSize() {
        this.testRequested = TestRound.isRequested(CrimxAPI.get().network().getStartProperties());
        Object requested = CrimxAPI.get().network().getStartProperties().get("size");
        GameSize size = GameSize.parse(requested != null ? requested.toString() : null);
        if (size == null) {
            size = GameSize.parse(this.getConfig().getString("default-size", "8x2"));
        }
        return size != null ? size : new GameSize(8, 2);
    }

    private Voting<Integer> createDurationVoting() {
        List<Integer> options = this.getConfig().getIntegerList("duration.options").stream()
                .filter(minutes -> minutes > 0).distinct().toList();
        int fallback = Math.max(1, this.getConfig().getInt("duration.default", 60));
        return new Voting<>(options.isEmpty() ? List.of(fallback) : options, fallback);
    }

    private PartyTeams<FibTeam> createPartyTeams() {
        return new PartyTeams<>(new PartyTeams.Handler<>() {
            @Override
            public @Nullable FibTeam getTeam(Player player) {
                FibPlayer fibPlayer = game.get(player);
                return fibPlayer != null ? fibPlayer.getTeam() : null;
            }

            @Override
            public boolean isKnown(Player player) {
                return game.isPlaying(player);
            }

            @Override
            public boolean isLocked() {
                return ForceItemBattle.this.isLocked();
            }

            @Override
            public List<FibTeam> getTeams() {
                return game.getTeams();
            }

            @Override
            public void setTeam(Player player, FibTeam team) {
                ForceItemBattle.this.setTeam(player, team);
            }
        }, this.size.teamSize());
    }

    // the time stands still until the round starts; players keep their items when they die
    private void prepareGameWorlds() {
        for (World world : this.getGameWorlds()) {
            world.setGameRule(GameRules.KEEP_INVENTORY, true);
            world.setGameRule(GameRules.ADVANCE_TIME, false);
            world.setGameRule(GameRules.ADVANCE_WEATHER, false);
            world.setStorm(false);
            world.setThundering(false);
        }
        this.getGameWorld().setTime(1000);
    }

    // ---------------------------------------------------------------- cloud

    /**
     * Tells the network whether players can be sent here: only while the server waits for players.
     * The lobby reads "size" to find servers for its quick join.
     */
    public void publishServerState() {
        boolean joinable = this.isPlayable() && this.getGamestate().isLobbyPhase();
        String motd = "ForceItemBattle " + this.size.getName();
        Bukkit.motd(Component.text(motd));
        CrimxAPI.get().network().publishServerState(motd, joinable ? this.size.getSlots() : this.size.getSlots() + 20,
                joinable, Map.of("size", this.size.getName()));
    }

    // ---------------------------------------------------------------- worlds

    /** @return the overworld the round is played in */
    public World getGameWorld() {
        return Bukkit.getWorlds().getFirst();
    }

    /** @return every world of the round (overworld, Nether, End) - all loaded worlds except the waiting lobby */
    public List<World> getGameWorlds() {
        Location lobby = this.waitingLobby.getSpawn();
        World lobbyWorld = lobby != null ? lobby.getWorld() : null;
        return Bukkit.getWorlds().stream().filter(world -> !world.equals(lobbyWorld)).toList();
    }

    /** @return where every team starts: on top of the spawn of the game world */
    public Location getGameSpawn() {
        World world = this.getGameWorld();
        Location spawn = world.getSpawnLocation();
        return world.getHighestBlockAt(spawn).getLocation().add(0.5, 1, 0.5);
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
        int players = this.game.getPlaying().size();
        // test round from the lobby: starts as soon as the admin is there
        if (players > 0 && !this.forcedStart && this.testRequested && this.getGamestate().isLobbyPhase()) {
            this.forceStart();
        }
        if (this.getGamestate() == Gamestate.IDLE && players >= this.getMinPlayers()) {
            this.startTimer(new LobbyTimer(this, this.getLobbyCountdownLength()));
        } else if (this.getGamestate() == Gamestate.LOBBY && players < this.getMinPlayers()) {
            this.forcedStart = false;
            Bukkit.broadcast(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Der Countdown wurde abgebrochen, da zu wenige Spieler online sind"));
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
     * Fixes the game duration (ten seconds before the start).
     */
    public void fixDuration() {
        this.durationMinutes = this.durationVoting.getResult();
        Titles.send(Bukkit.getServer(), Component.text(this.durationMinutes + " Minuten", NamedTextColor.GOLD),
                Component.text("Spielzeit", NamedTextColor.GRAY), 10, 60, 10);
        Bukkit.broadcast(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Die Runde dauert ", Messages.hl(this.durationMinutes + " Minuten")));
        this.scoreboardHandler.updateDuration();
    }

    /**
     * Puts everybody into a team and onto the spawn of the game world.
     */
    public void startRound() {
        if (this.durationMinutes <= 0) {
            this.fixDuration();
        }
        for (FibPlayer withoutSpace : this.game.assignMissingTeams()) {
            Player player = withoutSpace.getPlayer();
            if (player != null) {
                player.sendMessage(Messages.error(Prefix.FORCE_ITEM_BATTLE, "Für dich war kein Team mehr frei, du schaust zu"));
                this.makeSpectator(player);
            }
        }

        for (World world : this.getGameWorlds()) {
            world.setGameRule(GameRules.ADVANCE_TIME, true);
            world.setGameRule(GameRules.ADVANCE_WEATHER, true);
        }

        Location spawn = this.getGameSpawn();
        for (FibTeam team : this.game.getActiveTeams()) {
            // every team searches the items in its own order
            team.startRound(this.itemPool.shuffled());
            for (Player player : team.getMembers()) {
                this.prepareForRound(player, team);
                player.teleport(spawn);
            }
        }
        this.giveJokers();

        this.scoreboardHandler.startGame();
        this.startTimer(new PreGameTimer(this));
    }

    private void prepareForRound(Player player, FibTeam team) {
        player.closeInventory();
        GamePlayers.reset(player);
        player.setGameMode(GameMode.SURVIVAL);
        player.sendMessage(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Du spielst in ", team.getDisplayName()));
        CrimxPaper.getInstance().getCosmeticManager().stopActive(player);
        UUID uniqueId = player.getUniqueId();
        Tasks.async(() -> this.statsService.increment(uniqueId, FibStats.GAMES_PLAYED));
    }

    private void giveJokers() {
        int amount = Math.clamp(this.getConfig().getInt("jokers.amount", 3), 0, MAX_JOKERS);
        boolean perTeam = this.getConfig().getBoolean("jokers.per-team", true);
        if (amount == 0) {
            return;
        }
        for (FibTeam team : this.game.getActiveTeams()) {
            List<Player> members = team.getMembers();
            if (members.isEmpty()) {
                continue;
            }
            if (!perTeam) {
                members.forEach(player -> player.getInventory().addItem(createJoker(amount)));
                continue;
            }
            // the jokers of the team are spread as evenly as possible across its members
            int base = amount / members.size();
            int remainder = amount % members.size();
            for (int i = 0; i < members.size(); i++) {
                int share = base + (i < remainder ? 1 : 0);
                if (share > 0) {
                    members.get(i).getInventory().addItem(createJoker(share));
                }
            }
        }
    }

    /** Jokers are recognised by their material; the name is only for the player */
    public static ItemStack createJoker(int amount) {
        return new ItemBuilder(Material.BARRIER, amount)
                .setName(Messages.itemName("Joker", NamedTextColor.RED))
                .setLore(Component.empty(), Messages.item("Rechtsklick überspringt das gesuchte Item", NamedTextColor.GRAY))
                .toItemStack();
    }

    /**
     * Called when the countdown at the spawn is over: from now on items count.
     */
    public void startPlaying() {
        // the item displays are only shown in the INGAME state
        this.startTimer(new InGameTimer(this, this.durationMinutes * 60));
        for (FibTeam team : this.game.getActiveTeams()) {
            this.updateTeamDisplay(team);
            for (Player player : team.getMembers()) {
                player.showBossBar(team.getBossBar());
                player.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, 20 * 30, 1));
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 30, 0));
                if (this.settings.isEnabled(Setting.STARTER_TOOLS)) {
                    player.getInventory().addItem(starterTool(Material.DIAMOND_PICKAXE), starterTool(Material.DIAMOND_AXE));
                }
            }
        }
    }

    private static ItemStack starterTool(Material material) {
        return new ItemBuilder(material).setUnbreakable().addEnchant(Enchantment.EFFICIENCY, 1).toItemStack();
    }

    /**
     * Shows the current item of the team: boss bar, item above the heads, tab list and sidebar.
     */
    public void updateTeamDisplay(FibTeam team) {
        Material current = team.getCurrentItem();
        team.getBossBar().name(current != null
                ? this.iconManager.iconWithSpace(current).append(Component.translatable(current.translationKey()))
                : Component.text("Alle Items gefunden", NamedTextColor.GREEN));
        boolean showItem = this.getGamestate() == Gamestate.INGAME;
        for (FibPlayer fibPlayer : team.getPlayers()) {
            if (showItem) {
                fibPlayer.showItem(current);
            }
        }
        this.scoreboardHandler.updateTeam(team);
    }

    /**
     * Teleports a player of the round. The item above the head would block the teleport, so it is removed and
     * shown again afterwards.
     */
    public void teleport(Player player, Location location) {
        FibPlayer fibPlayer = this.game.get(player);
        if (fibPlayer == null || fibPlayer.getTeam() == null || fibPlayer.isSpectator()) {
            player.teleport(location);
            return;
        }
        fibPlayer.removeItem();
        player.teleport(location);
        if (this.getGamestate() == Gamestate.INGAME) {
            fibPlayer.showItem(fibPlayer.getTeam().getCurrentItem());
        }
    }

    /**
     * The time is up: rewards are handed out right away, then the results are revealed.
     */
    public void finish() {
        if (this.getGamestate().isOver()) {
            return;
        }
        List<FibTeam> ranking = this.game.getRanking();
        this.payRewards(ranking);
        // first leave INGAME: the teleport into the lobby world would otherwise show the items above the heads again
        this.startTimer(new ResultsTimer(this, ranking));

        Location lobby = this.waitingLobby.getSpawn();
        for (FibPlayer fibPlayer : this.game.getPlayers()) {
            fibPlayer.removeItem();
        }
        for (FibTeam team : this.game.getTeams()) {
            team.getMembers().forEach(player -> player.hideBossBar(team.getBossBar()));
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.closeInventory();
            GamePlayers.reset(player);
            player.setGameMode(GameMode.ADVENTURE);
            if (lobby != null) {
                player.teleport(lobby);
            }
        }

        this.scoreboardHandler.endGame();
    }

    // coins and statistics are written immediately; the messages follow after the results, they would reveal the ranking
    private void payRewards(List<FibTeam> ranking) {
        int perItem = Math.max(0, this.getConfig().getInt("coins.per-item", 2));
        List<Integer> placement = this.getConfig().getIntegerList("coins.placement");

        for (int i = 0; i < ranking.size(); i++) {
            FibTeam team = ranking.get(i);
            int rank = i + 1;
            int items = team.getItemsWithoutJokers();
            boolean scored = team.getFoundCount() > 0;
            boolean winner = i == 0 && scored;
            int coins = items * perItem + (scored && i < placement.size() ? Math.max(0, placement.get(i)) : 0);

            for (FibPlayer fibPlayer : team.getPlayers()) {
                UUID uniqueId = fibPlayer.getUniqueId();
                Tasks.async(() -> {
                    this.statsService.increment(uniqueId, FibStats.ITEMS_FOUND, items);
                    if (winner) {
                        this.statsService.increment(uniqueId, FibStats.GAMES_WON);
                    }
                    if (coins > 0) {
                        CrimxAPI.get().coins().add(uniqueId, coins);
                    }
                });
                this.rewards.add(new Reward(uniqueId, coins, items, rank));
            }
        }
    }

    /**
     * Called by the {@link ResultsTimer} after the ranking was revealed.
     */
    public void afterResults(List<FibTeam> ranking) {
        for (Reward reward : this.rewards) {
            Player player = Bukkit.getPlayer(reward.uniqueId());
            if (player != null && reward.coins() > 0) {
                player.sendMessage(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Du hast ",
                        Messages.text("+" + reward.coins() + " Coins", NamedTextColor.GREEN), " erhalten ",
                        Messages.text("(" + reward.items() + (reward.items() == 1 ? " Item" : " Items")
                                + ", Platz " + reward.rank() + ")", NamedTextColor.DARK_GRAY)));
            }
        }

        FibTeam winner = !ranking.isEmpty() && ranking.getFirst().getFoundCount() > 0 ? ranking.getFirst() : null;
        if (winner != null) {
            winner.getMembers().forEach(CrimxPaper.getInstance().getCosmeticManager()::playWinAnimation);
        }
        this.startTimer(new EndingTimer<>(this, Gamestate.ENDING, Prefix.FORCE_ITEM_BATTLE,
                this.getConfig().getString("lobby-task", "Lobby")));
    }

    /**
     * Turns a player who joined during the round (or had no team) into a spectator.
     */
    public void makeSpectator(Player player) {
        FibPlayer fibPlayer = this.game.join(player);
        fibPlayer.setTeam(null);
        fibPlayer.setSpectator(true);
        GamePlayers.reset(player);
        player.setGameMode(GameMode.SPECTATOR);
        player.teleport(this.getGameSpawn());
        this.scoreboardHandler.setTeam(player, null);
    }

    /**
     * A player of the round came back: everything bound to the session is restored, inventory and position
     * are kept by the server.
     */
    public void rejoin(Player player, FibPlayer fibPlayer) {
        FibTeam team = fibPlayer.getTeam();
        if (team == null) {
            return;
        }
        player.setGameMode(GameMode.SURVIVAL);
        player.showBossBar(team.getBossBar());
        if (this.getGamestate() == Gamestate.INGAME) {
            fibPlayer.showItem(team.getCurrentItem());
        }
        this.scoreboardHandler.setTeam(player, team);
        player.sendMessage(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Willkommen zurück, du bist wieder in ", team.getDisplayName()));
    }

    /**
     * Puts a player of the waiting lobby into a team (team selection and parties).
     */
    public void setTeam(Player player, FibTeam team) {
        FibPlayer fibPlayer = this.game.get(player);
        if (fibPlayer == null) {
            return;
        }
        FibTeam previous = fibPlayer.getTeam();
        fibPlayer.setTeam(team);
        this.inventories.updateTeam(previous);
        this.inventories.updateTeam(team);
        this.scoreboardHandler.setTeam(player, team);
    }

    // ---------------------------------------------------------------- state

    public boolean isPlayable() {
        return this.lobbyLoaded && !this.inSetup;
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
        // a forced start (admins, tests of custom sizes) also works alone
        return this.forcedStart ? 1 : this.size.getMinPlayers();
    }

    private int getLobbyCountdownLength() {
        return Math.max(LobbyTimer.LOCK_SECONDS + 1, this.getConfig().getInt("lobby-countdown", 60));
    }

    /** @return remaining seconds of the lobby countdown, the full countdown while waiting */
    public int getLobbyCountdown() {
        return this.timers.current() instanceof LobbyTimer lobbyTimer ? lobbyTimer.getCountdown() : this.getLobbyCountdownLength();
    }

    /** @return {@code true} once teams, votes and settings can no longer be changed */
    public boolean isLocked() {
        return !this.getGamestate().isLobbyPhase() || this.getLobbyCountdown() <= LobbyTimer.LOCK_SECONDS;
    }

    /** @return the fixed duration, the leading vote before it is fixed */
    public int getDurationMinutes() {
        return this.durationMinutes > 0 ? this.durationMinutes : this.durationVoting.getLeading();
    }

    public GameSize getSize() {
        return this.size;
    }

    public FibGame getGame() {
        return this.game;
    }

    public Settings getSettings() {
        return this.settings;
    }

    public Voting<Integer> getDurationVoting() {
        return this.durationVoting;
    }

    public StatsRepository getStatsService() {
        return this.statsService;
    }

    public ResourcePack getResourcePack() {
        return this.resourcePack;
    }

    public ItemTracker getItemTracker() {
        return this.itemTracker;
    }

    public ScoreboardHandler getScoreboardHandler() {
        return this.scoreboardHandler;
    }

    public Inventories getInventories() {
        return this.inventories;
    }

    public PartyTeams<FibTeam> getPartyTeams() {
        return this.partyTeams;
    }

    public WaitingLobby getWaitingLobby() {
        return this.waitingLobby;
    }
}
