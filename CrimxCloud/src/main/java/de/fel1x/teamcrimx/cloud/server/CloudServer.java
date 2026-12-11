package de.fel1x.teamcrimx.cloud.server;

import de.fel1x.teamcrimx.cloud.protocol.ClientKind;
import de.fel1x.teamcrimx.cloud.protocol.ServerLifecycle;
import de.fel1x.teamcrimx.cloud.protocol.ServerSnapshot;
import de.fel1x.teamcrimx.cloud.protocol.ServerState;
import de.fel1x.teamcrimx.cloud.task.Task;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * One server or proxy process: its folder, port, state and console. Output goes into
 * {@code logs/<name>.log}, the last lines are kept for {@code screen}.
 */
public final class CloudServer {

    private static final Logger LOGGER = LoggerFactory.getLogger(CloudServer.class);
    private static final int RECENT_LINES = 300;
    /** PID of the process, so a restarted controller can end servers of a crashed one */
    static final String PID_FILE = ".crimx-cloud.pid";

    private final String name;
    private final Task task;
    private final int taskServiceId;
    private final Set<String> groups;
    private final int port;
    private final Path directory;
    private final Path logFile;
    private final Map<String, Object> startProperties;
    private final Deque<String> recent = new ArrayDeque<>();
    private final List<Consumer<String>> screens = new CopyOnWriteArrayList<>();

    private volatile ServerLifecycle lifecycle = ServerLifecycle.PREPARED;
    private volatile @Nullable ServerState state;
    private volatile int onlineCount;
    private volatile boolean stopRequested;
    private volatile long startedAt;
    private volatile long startedNanos;
    private volatile boolean launching;
    private volatile boolean restartWhenConnected;
    private volatile @Nullable Path softwareJar;
    private final java.util.concurrent.atomic.AtomicBoolean startPermit = new java.util.concurrent.atomic.AtomicBoolean();
    private @Nullable Process process;
    private @Nullable BufferedWriter stdin;

    CloudServer(String name, Task task, int taskServiceId, Set<String> groups, int port, Path directory, Path logFile,
                Map<String, Object> startProperties) {
        this.name = name;
        this.task = task;
        this.taskServiceId = taskServiceId;
        this.groups = Set.copyOf(groups);
        this.port = port;
        this.directory = directory;
        this.logFile = logFile;
        this.startProperties = Map.copyOf(startProperties);
    }

    // ---------------------------------------------------------------- process

    synchronized void start(List<String> command, Map<String, String> environment) throws IOException {
        Files.createDirectories(this.logFile.getParent());
        if (Files.exists(this.logFile)) {
            Files.move(this.logFile, this.logFile.resolveSibling(this.logFile.getFileName() + ".1"), StandardCopyOption.REPLACE_EXISTING);
        }
        ProcessBuilder builder = new ProcessBuilder(command).directory(this.directory.toFile()).redirectErrorStream(true);
        builder.environment().putAll(environment);
        Process started = builder.start();
        this.process = started;
        Files.writeString(this.directory.resolve(PID_FILE), String.valueOf(started.pid()));
        this.stdin = new BufferedWriter(new OutputStreamWriter(started.getOutputStream(), StandardCharsets.UTF_8));
        this.startedAt = System.currentTimeMillis();
        this.startedNanos = System.nanoTime();
        this.lifecycle = ServerLifecycle.STARTING;
        Thread.ofVirtual().name("output-" + this.name).start(() -> this.pumpOutput(started));
    }

    private void pumpOutput(Process started) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(started.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter log = Files.newBufferedWriter(this.logFile, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                log.write(line);
                log.newLine();
                // chatty servers: flush once the current burst of output is written
                if (!reader.ready()) {
                    log.flush();
                }
                synchronized (this.recent) {
                    this.recent.addLast(line);
                    if (this.recent.size() > RECENT_LINES) {
                        this.recent.removeFirst();
                    }
                }
                for (Consumer<String> screen : this.screens) {
                    screen.accept(line);
                }
            }
        } catch (IOException exception) {
            LOGGER.debug("Output of {} ended", this.name, exception);
        }
    }

    /**
     * Sends a line to the console of the server.
     *
     * @return {@code false} if the process does not run
     */
    public synchronized boolean sendCommand(String line) {
        if (this.stdin == null || this.process == null || !this.process.isAlive()) {
            return false;
        }
        try {
            this.stdin.write(line);
            this.stdin.newLine();
            this.stdin.flush();
            return true;
        } catch (IOException exception) {
            LOGGER.warn("Could not send a command to {}", this.name, exception);
            return false;
        }
    }

    /** Asks the server to stop (console command); the manager kills it after the timeout */
    synchronized void requestStop() {
        this.stopRequested = true;
        this.lifecycle = ServerLifecycle.STOPPING;
        this.sendCommand(this.task.isProxy() ? "shutdown" : "stop");
    }

    synchronized void destroy(boolean forcibly) {
        this.stopRequested = true;
        if (this.process != null) {
            if (forcibly) {
                this.process.destroyForcibly();
            } else {
                this.process.destroy();
            }
        }
    }

    public synchronized @Nullable Process process() {
        return this.process;
    }

    public boolean isAlive() {
        Process current = this.process();
        return current != null && current.isAlive();
    }

    /**
     * Marks the server as being started; a second call (e.g. two start requests for the same
     * prepared server) returns {@code false}.
     */
    synchronized boolean beginLaunch() {
        if (this.launching) {
            return false;
        }
        this.launching = true;
        this.lifecycle = ServerLifecycle.STARTING;
        return true;
    }

    /** The server stops by itself (it said so before exiting) - its exit is not a crash */
    public void markStopping() {
        this.stopRequested = true;
        this.lifecycle = ServerLifecycle.STOPPING;
    }

    /** @return the server jar this server was started with, once it is started */
    public @Nullable Path softwareJar() {
        return this.softwareJar;
    }

    void setSoftwareJar(Path jar) {
        this.softwareJar = jar;
    }

    /** Velocity wrote its default config on this start; restart once it is up so the config gets patched */
    public boolean isRestartWhenConnected() {
        return this.restartWhenConnected;
    }

    void setRestartWhenConnected(boolean restart) {
        this.restartWhenConnected = restart;
    }

    /** Permit of the start limit, held from launch until the server is ready or gone */
    java.util.concurrent.atomic.AtomicBoolean startPermit() {
        return this.startPermit;
    }

    // ---------------------------------------------------------------- screen

    /** @return the last lines of the console */
    public List<String> recentLines() {
        synchronized (this.recent) {
            return List.copyOf(this.recent);
        }
    }

    public void addScreen(Consumer<String> screen) {
        this.screens.add(screen);
    }

    public void removeScreen(Consumer<String> screen) {
        this.screens.remove(screen);
    }

    // ---------------------------------------------------------------- state

    public ServerSnapshot snapshot(String host) {
        return new ServerSnapshot(this.name, this.task.name(), this.taskServiceId, this.groups,
                this.task.isProxy() ? ClientKind.PROXY : ClientKind.SERVER, this.lifecycle, this.task.lobby(), host,
                this.port, this.startProperties, this.state, this.onlineCount);
    }

    public String name() {
        return this.name;
    }

    public Task task() {
        return this.task;
    }

    public int taskServiceId() {
        return this.taskServiceId;
    }

    public Set<String> groups() {
        return this.groups;
    }

    public int port() {
        return this.port;
    }

    public Path directory() {
        return this.directory;
    }

    public Path logFile() {
        return this.logFile;
    }

    public Map<String, Object> startProperties() {
        return this.startProperties;
    }

    public ServerLifecycle lifecycle() {
        return this.lifecycle;
    }

    public void setLifecycle(ServerLifecycle lifecycle) {
        this.lifecycle = lifecycle;
    }

    public @Nullable ServerState state() {
        return this.state;
    }

    public void setState(@Nullable ServerState state) {
        this.state = state;
    }

    public int onlineCount() {
        return this.onlineCount;
    }

    public void setOnlineCount(int onlineCount) {
        this.onlineCount = onlineCount;
    }

    public boolean isStopRequested() {
        return this.stopRequested;
    }

    /** @return when the process was started, 0 if never */
    public long startedAt() {
        return this.startedAt;
    }

    /**
     * How long the process has been running, for timeouts. Unlike {@link #startedAt()} this
     * does not count time the machine was asleep (the monotonic clock stops on macOS and
     * Linux), so a laptop waking up does not kill servers that were frozen mid-start.
     *
     * @return milliseconds since the start, 0 if never started
     */
    public long runningMillis() {
        return this.startedAt == 0 ? 0 : (System.nanoTime() - this.startedNanos) / 1_000_000L;
    }
}
