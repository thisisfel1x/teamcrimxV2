package de.fel1x.teamcrimx.crimxlobby;

import de.fel1x.teamcrimx.crimxlobby.command.BuildCommand;
import de.fel1x.teamcrimx.crimxlobby.command.ConnectFourCommand;
import de.fel1x.teamcrimx.crimxlobby.command.ForceItemBattleCommand;
import de.fel1x.teamcrimx.crimxlobby.command.SetupServerCommand;
import de.fel1x.teamcrimx.crimxlobby.command.SetupCommand;
import de.fel1x.teamcrimx.crimxlobby.connectfour.ConnectFourManager;
import de.fel1x.teamcrimx.crimxlobby.inventory.CosmeticInventory;
import de.fel1x.teamcrimx.crimxlobby.inventory.LobbySwitcherInventory;
import de.fel1x.teamcrimx.crimxlobby.inventory.NavigatorInventory;
import de.fel1x.teamcrimx.crimxlobby.inventory.ProfileInventory;
import de.fel1x.teamcrimx.crimxlobby.listener.ConnectionListener;
import de.fel1x.teamcrimx.crimxlobby.listener.InteractListener;
import de.fel1x.teamcrimx.crimxlobby.listener.ProtectionListener;
import de.fel1x.teamcrimx.crimxlobby.listener.UpdateListener;
import de.fel1x.teamcrimx.crimxlobby.npc.LobbyNpcs;
import de.fel1x.teamcrimx.crimxlobby.npc.GameVariants;
import de.fel1x.teamcrimx.crimxlobby.npc.QuickJoinService;
import de.fel1x.teamcrimx.crimxlobby.npc.TestRoundService;
import de.fel1x.teamcrimx.crimxlobby.player.LobbyPlayerManager;
import de.fel1x.teamcrimx.crimxlobby.scoreboard.LobbyScoreboard;
import de.fel1x.teamcrimx.crimxlobby.setup.LobbySetup;
import de.fel1x.teamcrimx.crimxlobby.spawn.Spawn;
import de.fel1x.teamcrimx.crimxlobby.spawn.SpawnManager;
import de.fel1x.teamcrimx.crimxlobby.util.ServiceCache;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.CosmeticManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Objects;

public final class CrimxLobby extends JavaPlugin {

    private static final int ACTIONBAR_SECONDS_PER_MESSAGE = 10;

    private SpawnManager spawnManager;
    private ServiceCache serviceCache;
    private LobbyPlayerManager players;
    private LobbyScoreboard lobbyScoreboard;
    private ConnectFourManager connectFour;
    private GameVariants gameVariants;
    private QuickJoinService quickJoin;
    private TestRoundService testRounds;
    private LobbyNpcs npcs;
    private LobbySetup lobbySetup;

    private NavigatorInventory navigator;
    private LobbySwitcherInventory lobbySwitcher;
    private ProfileInventory profile;
    private CosmeticInventory cosmeticInventory;

    @Override
    public void onEnable() {
        this.saveDefaultConfig();

        this.spawnManager = new SpawnManager(this);
        this.spawnManager.load();
        this.serviceCache = new ServiceCache(this);

        this.players = new LobbyPlayerManager(this);
        this.lobbyScoreboard = new LobbyScoreboard();
        this.connectFour = new ConnectFourManager();
        this.gameVariants = new GameVariants(this.getConfig());
        this.quickJoin = new QuickJoinService(this);
        this.testRounds = new TestRoundService(this);

        this.navigator = new NavigatorInventory(this);
        this.lobbySwitcher = new LobbySwitcherInventory(this);
        this.profile = new ProfileInventory(this);
        this.cosmeticInventory = new CosmeticInventory(this);

        this.prepareWorld();
        this.npcs = new LobbyNpcs(this);
        this.npcs.spawn();
        this.lobbySetup = new LobbySetup(this);

        Bukkit.getPluginManager().registerEvents(new ConnectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ProtectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new InteractListener(this), this);
        Bukkit.getPluginManager().registerEvents(new UpdateListener(this), this);

        this.register("build", new BuildCommand(this));
        this.register("setup", new SetupCommand(this));
        this.register("connectfour", new ConnectFourCommand(this));
        this.register("forceitembattle", new ForceItemBattleCommand(this));
        this.register("setupserver", new SetupServerCommand(this));

        this.startActionbar();
    }

    // executor and tab completion of commands that offer both
    private void register(String name, CommandExecutor executor) {
        PluginCommand command = Objects.requireNonNull(this.getCommand(name), name);
        command.setExecutor(executor);
        if (executor instanceof TabCompleter completer) {
            command.setTabCompleter(completer);
        }
    }

    public LobbySetup getLobbySetup() {
        return this.lobbySetup;
    }

    @Override
    public void onDisable() {
        if (this.lobbySetup != null) {
            this.lobbySetup.close();
        }
        if (this.npcs != null) {
            this.npcs.remove();
        }
        if (this.lobbyScoreboard != null) {
            this.lobbyScoreboard.closeAll();
        }
    }

    private void prepareWorld() {
        Location spawn = this.spawnManager.get(Spawn.SPAWN);
        if (spawn == null) {
            this.getLogger().warning("Kein Spawn gesetzt! Nutze /setup SPAWN");
            return;
        }

        World world = spawn.getWorld();
        world.setSpawnLocation(spawn);
        world.setDifficulty(Difficulty.PEACEFUL);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.MOB_DROPS, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setTime(4000);
        world.setStorm(false);
        world.setThundering(false);

        // leftovers of a previous run (NPC headers, the dealer, dropped items)
        world.getEntities().stream().filter(entity -> !(entity instanceof Player)).forEach(org.bukkit.entity.Entity::remove);
    }

    private void startActionbar() {
        List<Component> messages = this.getConfig().getStringList("actionbar").stream()
                .map(MiniMessage.miniMessage()::deserialize).toList();
        if (messages.isEmpty()) {
            return;
        }

        int[] seconds = {0};
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            Component message = messages.get((seconds[0]++ / ACTIONBAR_SECONDS_PER_MESSAGE) % messages.size());
            Bukkit.getOnlinePlayers().forEach(player -> player.sendActionBar(message));
        }, 20L, 20L);
    }

    public CosmeticManager getCosmetics() {
        return CrimxPaper.getInstance().getCosmeticManager();
    }

    public SpawnManager getSpawnManager() {
        return this.spawnManager;
    }

    public ServiceCache getServiceCache() {
        return this.serviceCache;
    }

    public LobbyPlayerManager getPlayers() {
        return this.players;
    }

    public LobbyScoreboard getLobbyScoreboard() {
        return this.lobbyScoreboard;
    }

    public ConnectFourManager getConnectFour() {
        return this.connectFour;
    }

    public QuickJoinService getQuickJoin() {
        return this.quickJoin;
    }

    public TestRoundService getTestRounds() {
        return this.testRounds;
    }

    public GameVariants getGameVariants() {
        return this.gameVariants;
    }

    public LobbyNpcs getNpcs() {
        return this.npcs;
    }

    public NavigatorInventory getNavigator() {
        return this.navigator;
    }

    public LobbySwitcherInventory getLobbySwitcher() {
        return this.lobbySwitcher;
    }

    public ProfileInventory getProfile() {
        return this.profile;
    }

    public CosmeticInventory getCosmeticInventory() {
        return this.cosmeticInventory;
    }
}
