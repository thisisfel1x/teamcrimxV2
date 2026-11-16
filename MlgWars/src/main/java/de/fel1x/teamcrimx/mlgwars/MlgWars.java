package de.fel1x.teamcrimx.mlgwars;

import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardReader;
import de.dytanic.cloudnet.driver.CloudNetDriver;
import de.dytanic.cloudnet.driver.event.EventListener;
import de.dytanic.cloudnet.ext.bridge.BridgeHelper;
import de.dytanic.cloudnet.ext.bridge.bukkit.BukkitCloudNetHelper;
import de.dytanic.cloudnet.wrapper.event.service.ServiceInfoSnapshotConfigureEvent;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.commands.ForceModeCommand;
import de.fel1x.teamcrimx.mlgwars.commands.ItemMultiplierCommand;
import de.fel1x.teamcrimx.mlgwars.commands.SetupCommand;
import de.fel1x.teamcrimx.mlgwars.commands.StartCommand;
import de.fel1x.teamcrimx.mlgwars.commands.StatsCommand;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.gamestate.GamestateHandler;
import de.fel1x.teamcrimx.mlgwars.inventories.ForcemapInventory;
import de.fel1x.teamcrimx.mlgwars.inventories.GameTypeVoteInventory;
import de.fel1x.teamcrimx.mlgwars.inventories.GameTypeVoteInventory.ImplementedMode;
import de.fel1x.teamcrimx.mlgwars.inventories.KitInventory;
import de.fel1x.teamcrimx.mlgwars.inventories.SpectatorInventory;
import de.fel1x.teamcrimx.mlgwars.inventories.TeamInventory;
import de.fel1x.teamcrimx.mlgwars.kit.rework.InventoryKitManager;
import de.fel1x.teamcrimx.mlgwars.listener.ChatListener;
import de.fel1x.teamcrimx.mlgwars.listener.CombatListener;
import de.fel1x.teamcrimx.mlgwars.listener.ConnectionListener;
import de.fel1x.teamcrimx.mlgwars.listener.InteractListener;
import de.fel1x.teamcrimx.mlgwars.listener.MoveListener;
import de.fel1x.teamcrimx.mlgwars.listener.ProtectionListener;
import de.fel1x.teamcrimx.mlgwars.maphandler.LobbyWorld;
import de.fel1x.teamcrimx.mlgwars.maphandler.MapManager;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.GameType;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.SoloGameType;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.TeamGameType;
import de.fel1x.teamcrimx.mlgwars.objects.GameMap;
import de.fel1x.teamcrimx.mlgwars.scoreboard.ScoreboardHandler;
import de.fel1x.teamcrimx.mlgwars.stats.StatsService;
import de.fel1x.teamcrimx.mlgwars.timer.GameTimer;
import de.fel1x.teamcrimx.mlgwars.timer.IdleTimer;
import de.fel1x.teamcrimx.mlgwars.timer.LobbyTimer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;

public final class MlgWars extends JavaPlugin {

    private static MlgWars instance;

    private final Data data = new Data();
    private final GamestateHandler gamestateHandler = new GamestateHandler();
    private final List<Clipboard> trapperCages = new ArrayList<>();

    private StatsService statsService;
    private InventoryKitManager inventoryKitManager;
    private ScoreboardHandler scoreboardHandler;
    private LobbyWorld lobbyWorld;
    private MapManager mapManager;

    private KitInventory kitInventory;
    private TeamInventory teamInventory;
    private ForcemapInventory forcemapInventory;
    private SpectatorInventory spectatorInventory;
    private GameTypeVoteInventory gameTypeVoteInventory;

    private GameType gameType;
    private GameTimer timer;
    private @Nullable ImplementedMode forcedMode;
    private int itemMultiplier = 1;
    private int teamSize = 1;

    private boolean lobbyLoaded;
    private boolean noMap;
    private boolean inSetup;
    private boolean forcedStart;

    public static MlgWars getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        this.saveDefaultConfig();

        this.statsService = new StatsService();
        this.inventoryKitManager = new InventoryKitManager();
        this.scoreboardHandler = new ScoreboardHandler(this);
        this.gameType = new SoloGameType(this);

        this.lobbyWorld = new LobbyWorld(this);
        this.lobbyLoaded = this.lobbyWorld.load();
        this.mapManager = new MapManager(this);
        this.noMap = !this.mapManager.selectInitialMap();
        if (this.noMap) {
            this.getLogger().warning("Keine spielbare Map gefunden - der Server ist nur für das Setup nutzbar");
        }
        this.gameType = this.teamSize > 1 ? new TeamGameType(this) : new SoloGameType(this);

        this.kitInventory = new KitInventory(this);
        this.teamInventory = new TeamInventory(this);
        this.forcemapInventory = new ForcemapInventory(this);
        this.spectatorInventory = new SpectatorInventory(this);
        this.gameTypeVoteInventory = new GameTypeVoteInventory(this);
        this.loadTrapperCages();

        Bukkit.getPluginManager().registerEvents(new ConnectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ProtectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new CombatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new InteractListener(this), this);
        Bukkit.getPluginManager().registerEvents(new MoveListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ChatListener(this), this);

        this.register("start", new StartCommand(this));
        this.register("setup", new SetupCommand(this));
        this.register("stats", new StatsCommand(this));
        this.register("forcemode", new ForceModeCommand(this));
        this.register("multiplier", new ItemMultiplierCommand(this));

        CloudNetDriver.getInstance().getEventManager().registerListener(this);
        this.startTimer(new IdleTimer(this));
        this.publishServiceState();
    }

    @Override
    public void onDisable() {
        CloudNetDriver.getInstance().getEventManager().unregisterListener(this);
        if (this.timer != null) {
            this.timer.stop();
        }
        if (this.scoreboardHandler != null) {
            this.scoreboardHandler.closeAll();
        }
    }

    private void register(String name, CommandExecutor executor) {
        Objects.requireNonNull(this.getCommand(name), name).setExecutor(executor);
    }

    private void loadTrapperCages() {
        File[] files = new File(this.getDataFolder(), "schematics/trapper").listFiles();
        if (files == null || files.length == 0) {
            this.getLogger().warning("Keine Schematics für das Trapper-Kit gefunden (schematics/trapper)");
            return;
        }
        for (File file : files) {
            ClipboardFormat format = ClipboardFormats.findByFile(file);
            if (format == null) {
                continue;
            }
            try (ClipboardReader reader = format.getReader(new FileInputStream(file))) {
                this.trapperCages.add(reader.read());
            } catch (Exception exception) {
                this.getLogger().log(Level.WARNING, "Could not read schematic " + file.getName(), exception);
            }
        }
    }

    // ---------------------------------------------------------------- cloud

    /**
     * CloudNet rebuilds the service info on every update - custom properties have to be added
     * each time, otherwise they are gone after the first update. The lobby reads
     * {@code teamSize} to find servers for its quick join.
     */
    @EventListener
    public void on(ServiceInfoSnapshotConfigureEvent event) {
        event.getServiceInfoSnapshot().getProperties().append("teamSize", this.teamSize);
    }

    /**
     * Tells the cloud whether players can be sent to this server: only while it waits for players
     * with a working map. A server in setup or in a round counts as "ingame".
     */
    public void publishServiceState() {
        GameMap map = this.mapManager != null ? this.mapManager.getSelectedMap() : null;
        boolean joinable = this.isPlayable() && this.gamestateHandler.isLobbyPhase();

        if (map != null) {
            BukkitCloudNetHelper.setMotd(map.name() + " " + map.size().getName());
            // during a round the extra slots are for spectators
            BukkitCloudNetHelper.setMaxPlayers(joinable ? map.size().getSize() : map.size().getSize() + 30);
        }
        BukkitCloudNetHelper.setExtra(joinable ? "lobby" : "ingame");
        BukkitCloudNetHelper.setState(joinable ? "LOBBY" : "INGAME");
        BridgeHelper.updateServiceInfo();
    }

    // ---------------------------------------------------------------- game flow

    /**
     * Stops the active timer and starts the next phase.
     */
    public void startTimer(GameTimer next) {
        if (this.timer != null) {
            this.timer.stop();
        }
        this.timer = next;
        next.start();
    }

    public GameTimer getTimer() {
        return this.timer;
    }

    /**
     * Starts the countdown when enough players are online and aborts it when too many left.
     */
    public void checkLobbyState() {
        if (!this.isPlayable()) {
            return;
        }
        int players = this.data.getPlayers().size();
        Gamestate gamestate = this.gamestateHandler.getGamestate();

        if (gamestate == Gamestate.IDLE && players >= this.getMinPlayers()) {
            this.startTimer(new LobbyTimer(this));
        } else if (gamestate == Gamestate.LOBBY && players < this.getMinPlayers()) {
            this.forcedStart = false;
            Bukkit.broadcast(Messages.error(Prefix.MLGWARS,
                    "Der Countdown wurde abgebrochen, da zu wenige Spieler online sind"));
            this.startTimer(new IdleTimer(this));
        }
    }

    /**
     * Starts the round in ten seconds, even if the regular player minimum is not reached.
     */
    public void forceStart() {
        this.forcedStart = true;
        if (this.timer instanceof LobbyTimer lobbyTimer) {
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
                this.gameType = mode.create(this);
            }
        }
        this.gameType.setItemMultiplier(this.itemMultiplier);
        this.scoreboardHandler.updateMode();
    }

    /**
     * Called by the {@link MapManager} after a map (and its teams) was loaded.
     */
    public void onMapLoaded(GameMap map) {
        this.teamSize = map.size().getTeamSize();
        if (this.teamInventory != null) {
            this.teamInventory.rebuild();
        }
        this.scoreboardHandler.updateMap();
        this.publishServiceState();
    }

    /** @return {@code true} if rounds can be played (lobby and a map exist, not in setup) */
    public boolean isPlayable() {
        return this.lobbyLoaded && !this.noMap && !this.inSetup;
    }

    public boolean isInSetup() {
        return this.inSetup;
    }

    public void setInSetup(boolean inSetup) {
        this.inSetup = inSetup;
        if (this.gamestateHandler.isLobbyPhase()) {
            this.startTimer(new IdleTimer(this));
            this.checkLobbyState();
        }
        this.publishServiceState();
    }

    public int getMinPlayers() {
        return this.forcedStart ? 2 : this.teamSize * 2;
    }

    /** @return remaining seconds of the lobby countdown, the full countdown while waiting */
    public int getLobbyCountdown() {
        return this.timer instanceof LobbyTimer lobbyTimer ? lobbyTimer.getCountdown() : LobbyTimer.DEFAULT_COUNTDOWN;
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

    // ---------------------------------------------------------------- access

    public Component prefix() {
        return Prefix.MLGWARS;
    }

    public MiniMessage miniMessage() {
        return MiniMessage.miniMessage();
    }

    public Data getData() {
        return this.data;
    }

    public GamestateHandler getGamestateHandler() {
        return this.gamestateHandler;
    }

    public StatsService getStatsService() {
        return this.statsService;
    }

    public InventoryKitManager getInventoryKitManager() {
        return this.inventoryKitManager;
    }

    public ScoreboardHandler getScoreboardHandler() {
        return this.scoreboardHandler;
    }

    public LobbyWorld getLobbyWorld() {
        return this.lobbyWorld;
    }

    public MapManager getMapManager() {
        return this.mapManager;
    }

    public KitInventory getKitInventory() {
        return this.kitInventory;
    }

    public TeamInventory getTeamInventory() {
        return this.teamInventory;
    }

    public ForcemapInventory getForcemapInventory() {
        return this.forcemapInventory;
    }

    public SpectatorInventory getSpectatorInventory() {
        return this.spectatorInventory;
    }

    public GameTypeVoteInventory getGameTypeVoteInventory() {
        return this.gameTypeVoteInventory;
    }

    public List<Clipboard> getAllPossibleTrapperCages() {
        return this.trapperCages;
    }
}
