package de.fel1x.teamcrimx.cloud.server;

import de.fel1x.teamcrimx.cloud.Secrets;
import de.fel1x.teamcrimx.cloud.config.CloudConfig;
import de.fel1x.teamcrimx.cloud.protocol.CloudEnvironment;
import de.fel1x.teamcrimx.cloud.protocol.ServerLifecycle;
import de.fel1x.teamcrimx.cloud.software.SoftwareManager;
import de.fel1x.teamcrimx.cloud.task.Task;
import de.fel1x.teamcrimx.cloud.task.TaskRepository;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * All servers and proxies of the network: creates their folders, starts and stops the processes,
 * keeps {@code min-services} running and restarts crashed static servers (with backoff).
 */
public final class ServerManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(ServerManager.class);
    /** a server that ran shorter than this counts as crashed on start */
    private static final long CRASH_WINDOW_MILLIS = 60_000L;
    private static final long MAX_BACKOFF_MILLIS = 5 * 60_000L;
    /** a server that is not ready after this long no longer blocks other starts */
    private static final long START_SLOT_TIMEOUT_SECONDS = 120L;

    private final Path directory;
    private final CloudConfig config;
    private final TaskRepository tasks;
    private final SoftwareManager software;
    private final Secrets secrets;
    private final ServerFiles files;
    private final Map<String, CloudServer> servers = new LinkedHashMap<>();
    private final Map<String, Integer> failures = new HashMap<>();
    private final Map<String, Long> blockedUntil = new HashMap<>();
    // restarts whose replacement is not created yet, per task
    private final Map<String, Integer> pendingRestarts = new HashMap<>();
    private final List<ServerListener> listeners = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().name("server-manager").daemon().factory());
    private volatile boolean shuttingDown;
    private final java.util.concurrent.Semaphore startSlots;

    public ServerManager(Path directory, CloudConfig config, TaskRepository tasks, SoftwareManager software, Secrets secrets) {
        this.directory = directory;
        this.config = config;
        this.tasks = tasks;
        this.software = software;
        this.secrets = secrets;
        this.files = new ServerFiles(directory, config, secrets);
        this.startSlots = new java.util.concurrent.Semaphore(Math.max(1, config.maxParallelStarts()));
    }

    /** Cleans up folders of a crashed controller and starts keeping {@code min-services} */
    public void start() throws IOException {
        this.killOrphans(this.directory.resolve("running"));
        this.killOrphans(this.directory.resolve("static"));
        ServerFiles.deleteTree(this.directory.resolve("running"));
        Files.createDirectories(this.directory.resolve("running"));
        Files.createDirectories(this.directory.resolve("static"));
        this.scheduler.scheduleWithFixedDelay(this::tick, 2, 3, TimeUnit.SECONDS);
    }

    /*
     * Servers of a crashed controller still run, but without their console and process handle
     * they cannot be managed - they are ended, min-services starts fresh ones.
     */
    private void killOrphans(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return;
        }
        try (var folders = Files.list(folder)) {
            for (Path serverFolder : folders.toList()) {
                Path pidFile = serverFolder.resolve(CloudServer.PID_FILE);
                if (!Files.isRegularFile(pidFile)) {
                    continue;
                }
                try {
                    long pid = Long.parseLong(Files.readString(pidFile).trim());
                    ProcessHandle.of(pid)
                            .filter(handle -> handle.info().command().map(command -> command.contains("java")).orElse(false))
                            .ifPresent(handle -> {
                                LOGGER.warn("Ending {} (PID {}), left over from the last run", serverFolder.getFileName(), pid);
                                handle.destroy();
                                try {
                                    handle.onExit().get(this.config.stopTimeoutSeconds(), TimeUnit.SECONDS);
                                } catch (Exception exception) {
                                    handle.destroyForcibly();
                                }
                            });
                } catch (NumberFormatException exception) {
                    LOGGER.debug("Invalid PID file {}", pidFile);
                }
                Files.deleteIfExists(pidFile);
            }
        }
    }

    public void addListener(ServerListener listener) {
        this.listeners.add(listener);
    }

    // ---------------------------------------------------------------- queries

    public synchronized @Nullable CloudServer server(String name) {
        for (CloudServer server : this.servers.values()) {
            if (server.name().equalsIgnoreCase(name)) {
                return server;
            }
        }
        return null;
    }

    public synchronized List<CloudServer> servers() {
        return List.copyOf(this.servers.values());
    }

    /** @return the server jars of all servers, so an update does not delete one in use */
    public synchronized Set<Path> jarsInUse() {
        Set<Path> jars = new HashSet<>();
        for (CloudServer server : this.servers.values()) {
            if (server.softwareJar() != null) {
                jars.add(server.softwareJar());
            }
        }
        return jars;
    }

    public synchronized List<CloudServer> serversOf(String task) {
        return this.servers.values().stream().filter(server -> server.task().name().equalsIgnoreCase(task)).toList();
    }

    // ---------------------------------------------------------------- create and start

    /**
     * Creates a server of the task and starts it in the background (a download or patch may take a
     * while the first time).
     *
     * @param properties start properties, added to the defaults of the task
     * @return the new server
     * @throws IllegalStateException if the task allows no further server
     */
    public CloudServer start(Task task, Map<String, Object> properties) {
        CloudServer server = this.create(task, properties);
        this.launch(server);
        return server;
    }

    /** Creates a server without starting it ({@link ServerLifecycle#PREPARED}) */
    public CloudServer prepare(Task task, Map<String, Object> properties) {
        return this.create(task, properties);
    }

    /** Starts a prepared server */
    public boolean startPrepared(String name) {
        CloudServer server = this.server(name);
        if (server == null || server.lifecycle() != ServerLifecycle.PREPARED) {
            return false;
        }
        this.launch(server);
        return true;
    }

    private void releaseStartSlot(CloudServer server) {
        if (server.startPermit().compareAndSet(true, false)) {
            this.startSlots.release();
        }
    }

    private synchronized CloudServer create(Task task, Map<String, Object> properties) {
        if (this.shuttingDown) {
            throw new IllegalStateException("Die Cloud fährt herunter");
        }
        List<CloudServer> existing = this.serversOf(task.name());
        if (task.maxServices() >= 0 && existing.size() >= task.maxServices()) {
            throw new IllegalStateException("Task " + task.name() + " hat bereits " + existing.size() + " von "
                    + task.maxServices() + " Servern");
        }
        Set<Integer> usedIds = new HashSet<>();
        existing.forEach(server -> usedIds.add(server.taskServiceId()));
        int id = 1;
        while (usedIds.contains(id)) {
            id++;
        }
        String name = task.name() + "-" + id;
        int port = this.allocatePort(task);
        Path folder = this.directory.resolve(task.staticServer() ? "static" : "running").resolve(name);
        Map<String, Object> startProperties = new LinkedHashMap<>(task.properties());
        startProperties.putAll(properties);
        Set<String> groups = new LinkedHashSet<>(task.groups());
        CloudServer server = new CloudServer(name, task, id, groups, port, folder,
                this.directory.resolve("logs").resolve(name + ".log"), startProperties);
        this.servers.put(name.toLowerCase(Locale.ROOT), server);
        this.fireChanged(server);
        return server;
    }

    private int allocatePort(Task task) {
        Set<Integer> used = new HashSet<>();
        this.servers.values().forEach(server -> used.add(server.port()));
        if (task.port() > 0) {
            if (used.contains(task.port())) {
                throw new IllegalStateException("Port " + task.port() + " von " + task.name() + " ist schon belegt");
            }
            return task.port();
        }
        for (int port = this.config.serverPortStart(); port < 65535; port++) {
            if (!used.contains(port) && isFree(port)) {
                return port;
            }
        }
        throw new IllegalStateException("Kein freier Port mehr");
    }

    private static boolean isFree(int port) {
        try (ServerSocket socket = new ServerSocket(port, 1, InetAddress.getLoopbackAddress())) {
            socket.setReuseAddress(true);
            return true;
        } catch (IOException exception) {
            return false;
        }
    }

    // folder, software and process - on a virtual thread, a download must not block the caller
    private void launch(CloudServer server) {
        if (!server.beginLaunch()) {
            return;
        }
        this.fireChanged(server);
        Thread.ofVirtual().name("start-" + server.name()).start(() -> {
            try {
                // many servers at once (start of the network, a full queue) would fight for CPU and disk
                this.startSlots.acquire();
                server.startPermit().set(true);
                this.scheduler.schedule(() -> this.releaseStartSlot(server), START_SLOT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                if (server.isStopRequested() || this.shuttingDown) {
                    this.releaseStartSlot(server);
                    this.remove(server);
                    return;
                }
                Task task = server.task();
                if (!task.isProxy() && !this.config.acceptEula()) {
                    throw new IllegalStateException("servers.accept-eula is false in config.yml - accept the Minecraft EULA"
                            + " (https://aka.ms/MinecraftEULA) and restart the controller");
                }
                String java = this.javaExecutable();
                SoftwareManager.Prepared prepared = this.software.prepare(task.software(), java);
                server.setSoftwareJar(prepared.jar());
                boolean copyTemplates = !task.staticServer() || !Files.isDirectory(server.directory());
                if (!task.staticServer()) {
                    ServerFiles.deleteTree(server.directory());
                }
                this.files.prepare(server, this.tasks.templatesOf(task), copyTemplates);
                if (server.isStopRequested()) {
                    throw new IllegalStateException("stopped before its process was started");
                }
                server.start(this.command(task, prepared, java), Map.of(
                        CloudEnvironment.ENV_HUB, "ws://" + this.config.hubHost() + ":" + this.config.hubPort() + "/hub",
                        CloudEnvironment.ENV_TOKEN, this.secrets.hubToken()));
                LOGGER.info("Started {} (port {})", server.name(), server.port());
                this.fireChanged(server);
                server.process().onExit().thenRun(() -> this.exited(server));
            } catch (IOException | IllegalStateException exception) {
                // expected problems (missing jar, EULA, download) - the message says everything
                LOGGER.error("{} could not be started: {}", server.name(), exception.getMessage());
                this.releaseStartSlot(server);
                this.markFailure(server.task());
                this.remove(server);
            } catch (RuntimeException exception) {
                LOGGER.error("{} could not be started: {}", server.name(), exception.getMessage(), exception);
                this.releaseStartSlot(server);
                this.markFailure(server.task());
                this.remove(server);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                this.releaseStartSlot(server);
                this.remove(server);
            }
        });
    }

    private List<String> command(Task task, SoftwareManager.Prepared prepared, String java) {
        List<String> command = new ArrayList<>();
        command.add(java);
        command.add("-Xms" + task.memory() + "M");
        command.add("-Xmx" + task.memory() + "M");
        command.addAll(task.isProxy() ? this.config.velocityFlags() : this.config.paperFlags());
        command.addAll(task.jvmFlags());
        if (prepared.bundlerRepo() != null) {
            command.add("-DbundlerRepoDir=" + prepared.bundlerRepo().toAbsolutePath());
        }
        command.add("-jar");
        command.add(prepared.jar().toAbsolutePath().toString());
        if (!task.isProxy()) {
            command.add("--nogui");
        }
        return command;
    }

    private String javaExecutable() {
        if (!this.config.java().isBlank()) {
            return this.config.java();
        }
        return ProcessHandle.current().info().command()
                .orElse(Path.of(System.getProperty("java.home"), "bin", "java").toString());
    }

    // ---------------------------------------------------------------- stop

    /** Asks the server to stop; it is killed if it does not stop within the timeout */
    public boolean stop(String name) {
        CloudServer server = this.server(name);
        if (server == null) {
            return false;
        }
        this.stop(server);
        return true;
    }

    private void stop(CloudServer server) {
        if (server.process() == null) {
            // not started yet (prepared or waiting for a start slot)
            server.markStopping();
            this.remove(server);
            return;
        }
        server.requestStop();
        this.fireChanged(server);
        this.killIfStillAlive(server);
    }

    /**
     * The server announced its own stop. It has to exit within the stop timeout: a Paper server
     * whose CrimxAPI plugin failed to enable says so as well, but keeps running without it.
     */
    public void stopping(CloudServer server) {
        if (server.isStopRequested()) {
            // the controller asked for it (stop, restart, shutdown) and already watches the exit
            return;
        }
        boolean wasReady = server.lifecycle() == ServerLifecycle.ONLINE;
        server.markStopping();
        if (!wasReady) {
            LOGGER.warn("{} stops before it was ready - its log is in logs/", server.name());
            this.markFailure(server.task());
        }
        this.fireChanged(server);
        this.killIfStillAlive(server);
    }

    private void killIfStillAlive(CloudServer server) {
        if (this.shuttingDown) {
            // shutdown() waits for every server itself
            return;
        }
        this.scheduler.schedule(() -> {
            if (server.isAlive()) {
                LOGGER.warn("{} did not stop within {} s, killing it", server.name(), this.config.stopTimeoutSeconds());
                server.destroy(false);
                this.scheduler.schedule(() -> server.destroy(true), 10, TimeUnit.SECONDS);
            }
        }, this.config.stopTimeoutSeconds(), TimeUnit.SECONDS);
    }

    /** Kills the process at once */
    public boolean kill(String name) {
        CloudServer server = this.server(name);
        if (server == null) {
            return false;
        }
        if (server.process() == null) {
            server.markStopping();
            this.remove(server);
        } else {
            server.destroy(true);
        }
        return true;
    }

    /**
     * Stops the server and starts a new one of the same task (same name for static servers once
     * the old process is gone).
     */
    public boolean restart(String name) {
        CloudServer server = this.server(name);
        if (server == null) {
            return false;
        }
        Task task = this.tasks.task(server.task().name());
        Map<String, Object> properties = server.startProperties();
        String taskName = server.task().name();
        // until the replacement exists, min-services must not start one of its own
        synchronized (this) {
            this.pendingRestarts.merge(taskName, 1, Integer::sum);
        }
        this.stop(server);
        Process process = server.process();
        CompletableFuture<?> gone = process != null ? process.onExit() : CompletableFuture.completedFuture(null);
        gone.thenRun(() -> this.scheduler.schedule(() -> {
            try {
                if (task != null && !this.shuttingDown) {
                    this.start(task, properties);
                }
            } catch (IllegalStateException exception) {
                LOGGER.warn("Restart of {} failed: {}", name, exception.getMessage());
            } finally {
                synchronized (this) {
                    this.pendingRestarts.computeIfPresent(taskName, (key, count) -> count > 1 ? count - 1 : null);
                }
            }
        }, 1, TimeUnit.SECONDS));
        return true;
    }

    /**
     * Stops everything: game servers first, then lobbies, then proxies, so players are not kicked
     * into a server that is going down.
     */
    public void shutdown() {
        this.shuttingDown = true;
        this.scheduler.shutdownNow();
        List<CloudServer> order = new ArrayList<>(this.servers());
        order.sort(Comparator.comparingInt(server -> server.task().isProxy() ? 2 : server.task().lobby() ? 1 : 0));
        int[] stages = {0, 1, 2};
        for (int stage : stages) {
            List<CloudServer> current = order.stream()
                    .filter(server -> (server.task().isProxy() ? 2 : server.task().lobby() ? 1 : 0) == stage).toList();
            for (CloudServer server : current) {
                if (server.isAlive()) {
                    server.requestStop();
                }
            }
            long deadline = System.currentTimeMillis() + this.config.stopTimeoutSeconds() * 1000L;
            for (CloudServer server : current) {
                Process process = server.process();
                if (process == null) {
                    continue;
                }
                try {
                    if (!process.waitFor(Math.max(1, deadline - System.currentTimeMillis()), TimeUnit.MILLISECONDS)) {
                        LOGGER.warn("{} did not stop in time, killing it", server.name());
                        process.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    process.destroyForcibly();
                }
            }
        }
        try {
            ServerFiles.deleteTree(this.directory.resolve("running"));
        } catch (IOException exception) {
            LOGGER.warn("Could not clean up the running folder", exception);
        }
    }

    // ---------------------------------------------------------------- templates

    /**
     * Copies the folder of a server into a template (by default the last template of its task).
     * A running Paper server saves its worlds first.
     */
    public String copyToTemplate(String name, @Nullable String template) throws IOException, InterruptedException {
        CloudServer server = this.server(name);
        if (server == null) {
            throw new IOException("Unbekannter Server: " + name);
        }
        List<String> templates = server.task().templates();
        String target = template != null ? template : templates.isEmpty() ? null : templates.getLast();
        if (target == null) {
            throw new IOException("Der Task hat keine Templates, gib eines an");
        }
        if (server.isAlive() && !server.task().isProxy()) {
            server.sendCommand("save-all flush");
            Thread.sleep(3000L);
        }
        this.files.copyToTemplate(server, target);
        return target;
    }

    public void createTemplate(String name) throws IOException {
        this.files.createTemplate(name);
    }

    // ---------------------------------------------------------------- lifecycle

    private void exited(CloudServer server) {
        int code = server.process() != null ? server.process().exitValue() : -1;
        this.releaseStartSlot(server);
        // a server that stops by itself says so first; exit code 0 is a clean stop as well
        boolean crashed = !server.isStopRequested() && code != 0;
        long ranFor = System.currentTimeMillis() - server.startedAt();
        if (crashed) {
            LOGGER.warn("{} exited unexpectedly (code {}) after {} s", server.name(), code, ranFor / 1000);
        } else {
            LOGGER.info("{} stopped", server.name());
        }
        // exiting right after the start without saying so (even with code 0, e.g. a missing EULA) is a failed start
        if (!server.isStopRequested() && ranFor < CRASH_WINDOW_MILLIS) {
            this.markFailure(server.task());
        } else if (ranFor >= CRASH_WINDOW_MILLIS) {
            synchronized (this) {
                this.failures.remove(server.task().name());
            }
        }
        this.remove(server);
        if (crashed && server.task().staticServer() && !this.shuttingDown) {
            // static servers come back after the backoff; with min-services the tick does that
            Task task = this.tasks.task(server.task().name());
            if (task != null && task.minServices() == 0) {
                this.scheduler.schedule(() -> this.startIfAllowed(task), this.backoffOf(task), TimeUnit.MILLISECONDS);
            }
        }
    }

    private void remove(CloudServer server) {
        synchronized (this) {
            this.servers.remove(server.name().toLowerCase(Locale.ROOT));
        }
        if (!server.task().staticServer()) {
            try {
                ServerFiles.deleteTree(server.directory());
            } catch (IOException exception) {
                LOGGER.warn("Could not delete the folder of {}", server.name(), exception);
            }
        }
        this.listeners.forEach(listener -> listener.removed(server));
    }

    public void fireChanged(CloudServer server) {
        if (server.lifecycle() == ServerLifecycle.ONLINE || server.lifecycle() == ServerLifecycle.STOPPING) {
            this.releaseStartSlot(server);
        }
        this.listeners.forEach(listener -> listener.changed(server));
    }

    private synchronized void markFailure(Task task) {
        int count = this.failures.merge(task.name(), 1, Integer::sum);
        long backoff = Math.min(MAX_BACKOFF_MILLIS, 5_000L << Math.min(10, count - 1));
        this.blockedUntil.put(task.name(), System.currentTimeMillis() + backoff);
    }

    private synchronized int pendingRestartsOf(Task task) {
        return this.pendingRestarts.getOrDefault(task.name(), 0);
    }

    private synchronized long backoffOf(Task task) {
        return Math.max(1_000L, this.blockedUntil.getOrDefault(task.name(), 0L) - System.currentTimeMillis());
    }

    private void startIfAllowed(Task task) {
        synchronized (this) {
            if (this.shuttingDown || System.currentTimeMillis() < this.blockedUntil.getOrDefault(task.name(), 0L)) {
                return;
            }
        }
        try {
            this.start(task, Map.of());
        } catch (IllegalStateException exception) {
            LOGGER.debug("Not started: {}", exception.getMessage());
        }
    }

    // keeps min-services of every task
    private void tick() {
        try {
            this.killStalledStarts();
            for (Task task : this.tasks.tasks()) {
                long running = this.serversOf(task.name()).stream()
                        .filter(server -> server.lifecycle() != ServerLifecycle.STOPPING).count()
                        + this.pendingRestartsOf(task);
                if (running < task.minServices()) {
                    this.startIfAllowed(task);
                }
            }
        } catch (RuntimeException exception) {
            LOGGER.error("Keeping min-services failed", exception);
        }
    }

    // a server that hangs while starting (plugin error, no hub connection) would block its task forever
    private void killStalledStarts() {
        int timeout = this.config.startTimeoutSeconds();
        if (timeout <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        for (CloudServer server : this.servers()) {
            if (server.lifecycle() == ServerLifecycle.STARTING && server.process() != null && !server.isStopRequested()
                    && now - server.startedAt() > timeout * 1000L) {
                LOGGER.warn("{} is not ready after {} s - killing it, its log is in logs/", server.name(), timeout);
                this.markFailure(server.task());
                server.destroy(true);
            }
        }
    }
}
