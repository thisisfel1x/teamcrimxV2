package de.fel1x.teamcrimx.crimxapi;

import de.fel1x.teamcrimx.crimxapi.clan.ClanService;
import de.fel1x.teamcrimx.crimxapi.coins.CoinService;
import de.fel1x.teamcrimx.crimxapi.cosmetic.CosmeticService;
import de.fel1x.teamcrimx.crimxapi.database.MongoDB;
import de.fel1x.teamcrimx.crimxapi.friends.FriendService;
import de.fel1x.teamcrimx.crimxapi.match.MatchAssignmentService;
import de.fel1x.teamcrimx.crimxapi.match.MatchIds;
import de.fel1x.teamcrimx.crimxapi.match.MatchRouter;
import de.fel1x.teamcrimx.crimxapi.match.MatchService;
import de.fel1x.teamcrimx.crimxapi.network.NetworkBridge;
import de.fel1x.teamcrimx.crimxapi.nick.NickService;
import de.fel1x.teamcrimx.crimxapi.party.PartyService;
import de.fel1x.teamcrimx.crimxapi.queue.QueueService;
import de.fel1x.teamcrimx.crimxapi.server.ServerType;
import de.fel1x.teamcrimx.crimxapi.user.UserService;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Entry point of the platform independent network API.
 * <p>
 * There is exactly one instance per JVM. It is created by the platform plugin through
 * {@link #init(CrimxConfig, NetworkBridge, ServerType)} and owns the one and only MongoDB client.
 * Never create additional instances - use {@link #get()}.
 * <p>
 * All service methods are blocking. Call them through {@link #async(Supplier)} or from an
 * asynchronous context, never from the server main thread.
 */
public final class CrimxAPI {

    private static volatile CrimxAPI instance;

    private final Logger logger = Logger.getLogger("CrimxAPI");
    private final ExecutorService executor = Executors.newThreadPerTaskExecutor(
            Thread.ofVirtual().name("crimx-api-", 0).factory());

    private final MongoDB mongoDB;
    private final NetworkBridge network;
    private final ServerType serverType;

    private final UserService users;
    private final CoinService coins;
    private final FriendService friends;
    private final PartyService parties;
    private final ClanService clans;
    private final CosmeticService cosmetics;
    private final NickService nicks;
    private final QueueService queue;
    private final MatchService matches;
    private final MatchAssignmentService assignments;
    private final MatchIds matchIds;
    private final MatchRouter matchRouter;

    private CrimxAPI(CrimxConfig config, NetworkBridge network, ServerType serverType) {
        this.network = network;
        this.serverType = serverType;
        this.mongoDB = new MongoDB(config);

        this.users = new UserService(this);
        this.coins = new CoinService(this);
        this.friends = new FriendService(this);
        this.parties = new PartyService(this);
        this.clans = new ClanService(this);
        this.cosmetics = new CosmeticService(this);
        this.nicks = new NickService(this);
        this.queue = new QueueService(this);
        this.matches = new MatchService(this);
        this.assignments = new MatchAssignmentService(this);
        this.matchIds = new MatchIds(this);
        this.matchRouter = new MatchRouter(this);
    }

    public static synchronized CrimxAPI init(CrimxConfig config, NetworkBridge network, ServerType serverType) {
        if (instance != null) {
            throw new IllegalStateException("CrimxAPI is already initialized");
        }
        instance = new CrimxAPI(config, network, serverType);
        return instance;
    }

    public static CrimxAPI get() {
        CrimxAPI api = instance;
        if (api == null) {
            throw new IllegalStateException("CrimxAPI is not initialized yet - is the CrimxAPI plugin enabled?");
        }
        return api;
    }

    /** @deprecated use {@link #get()} */
    @Deprecated
    public static CrimxAPI getInstance() {
        return get();
    }

    public static synchronized void shutdown() {
        CrimxAPI api = instance;
        if (api == null) {
            return;
        }
        instance = null;
        api.executor.shutdown();
        try {
            if (!api.executor.awaitTermination(5, TimeUnit.SECONDS)) {
                api.logger.warning("Some database tasks did not finish in time");
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        api.mongoDB.close();
    }

    /**
     * Runs a blocking task off the calling thread. Failures are logged instead of being swallowed.
     */
    public <T> CompletableFuture<T> async(Supplier<T> task) {
        return CompletableFuture.supplyAsync(task, this.executor).whenComplete((result, throwable) -> {
            if (throwable != null) {
                this.logger.log(Level.SEVERE, "Async task failed", throwable);
            }
        });
    }

    public CompletableFuture<Void> async(Runnable task) {
        return this.async(() -> {
            task.run();
            return null;
        });
    }

    public MongoDB getMongoDB() {
        return this.mongoDB;
    }

    public NetworkBridge network() {
        return this.network;
    }

    public ServerType getServerType() {
        return this.serverType;
    }

    public Logger getLogger() {
        return this.logger;
    }

    public UserService users() {
        return this.users;
    }

    public CoinService coins() {
        return this.coins;
    }

    public FriendService friends() {
        return this.friends;
    }

    public PartyService parties() {
        return this.parties;
    }

    public ClanService clans() {
        return this.clans;
    }

    public CosmeticService cosmetics() {
        return this.cosmetics;
    }

    public NickService nicks() {
        return this.nicks;
    }

    public QueueService queue() {
        return this.queue;
    }

    public MatchService matches() {
        return this.matches;
    }

    public MatchAssignmentService assignments() {
        return this.assignments;
    }

    public MatchIds matchIds() {
        return this.matchIds;
    }

    public MatchRouter matchRouter() {
        return this.matchRouter;
    }
}
