package de.fel1x.teamcrimx.cloud;

import de.fel1x.teamcrimx.cloud.command.CommandManager;
import de.fel1x.teamcrimx.cloud.command.GroupCommand;
import de.fel1x.teamcrimx.cloud.command.HelpCommand;
import de.fel1x.teamcrimx.cloud.command.MaintenanceCommand;
import de.fel1x.teamcrimx.cloud.command.PlayerCommands;
import de.fel1x.teamcrimx.cloud.command.ServerCommands;
import de.fel1x.teamcrimx.cloud.command.ShutdownCommand;
import de.fel1x.teamcrimx.cloud.command.SoftwareCommand;
import de.fel1x.teamcrimx.cloud.command.TaskCommand;
import de.fel1x.teamcrimx.cloud.command.TemplateCommand;
import de.fel1x.teamcrimx.cloud.command.UserCommand;
import de.fel1x.teamcrimx.cloud.config.CloudConfig;
import de.fel1x.teamcrimx.cloud.config.NetworkSettings;
import de.fel1x.teamcrimx.cloud.console.Console;
import de.fel1x.teamcrimx.cloud.hub.Hub;
import de.fel1x.teamcrimx.cloud.panel.Panel;
import de.fel1x.teamcrimx.cloud.panel.UserStore;
import de.fel1x.teamcrimx.cloud.server.ServerManager;
import de.fel1x.teamcrimx.cloud.software.SoftwareManager;
import de.fel1x.teamcrimx.cloud.task.Software;
import de.fel1x.teamcrimx.cloud.task.Task;
import de.fel1x.teamcrimx.cloud.task.TaskRepository;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The controller of the own cloud system. Runs in the folder it was started in
 * ({@code java -jar CrimxCloud.jar}) and keeps everything there: config, tasks, groups,
 * templates, software, server folders and logs.
 */
public final class CrimxCloud {

    private static final Logger LOGGER = LoggerFactory.getLogger(CrimxCloud.class);

    private final Path directory;
    /** first look for new builds a while after the start, the servers need the bandwidth first */
    private static final long FIRST_UPDATE_CHECK_MINUTES = 10;

    private final AtomicBoolean stopped = new AtomicBoolean();
    private final ScheduledExecutorService updates = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().name("software-updates").daemon().factory());
    private volatile CloudConfig config;
    private Secrets secrets;
    private NetworkSettings network;
    private TaskRepository tasks;
    private SoftwareManager software;
    private ServerManager servers;
    private Hub hub;
    private UserStore users;
    private Panel panel;
    private CommandManager commands;
    private @Nullable Console console;

    private CrimxCloud(Path directory) {
        this.directory = directory;
    }

    public static void main(String[] args) {
        CrimxCloud cloud = new CrimxCloud(Path.of("").toAbsolutePath());
        try {
            cloud.start();
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("CrimxCloud could not start", exception);
            cloud.stop();
            System.exit(1);
            return;
        }
        cloud.runConsole();
    }

    private void start() throws IOException {
        LOGGER.info("Starting CrimxCloud in {}", this.directory);
        this.config = CloudConfig.load(this.directory);
        if (!this.config.acceptEula()) {
            LOGGER.warn("servers.accept-eula is false: Paper servers stop until you accept the Minecraft EULA in config.yml");
        }
        this.secrets = Secrets.load(this.directory);
        this.network = NetworkSettings.load(this.directory);
        this.tasks = new TaskRepository(this.directory);
        this.tasks.load();
        this.checkTemplates();
        this.software = new SoftwareManager(this.directory, this.config);
        this.servers = new ServerManager(this.directory, this.config, this.tasks, this.software, this.secrets);
        this.hub = new Hub(this);
        this.users = new UserStore(this.directory);
        this.users.load();
        this.panel = new Panel(this, this.users);

        this.commands = new CommandManager();
        this.commands.register(new HelpCommand(this.commands));
        this.commands.register(new TaskCommand(this));
        this.commands.register(new GroupCommand(this));
        this.commands.register(new TemplateCommand(this));
        ServerCommands.registerAll(this, this.commands);
        PlayerCommands.registerAll(this, this.commands);
        this.commands.register(new MaintenanceCommand(this));
        this.commands.register(new UserCommand(this));
        this.commands.register(new SoftwareCommand(this));
        this.commands.register(new ShutdownCommand(this));

        Runtime.getRuntime().addShutdownHook(Thread.ofPlatform().name("shutdown").unstarted(this::stop));
        // the hub first: servers started by min-services connect right away
        this.hub.start();
        this.panel.start();
        this.servers.start();
        int hours = this.config.updateCheckHours();
        if (hours > 0) {
            this.updates.scheduleWithFixedDelay(this::checkForUpdates, FIRST_UPDATE_CHECK_MINUTES,
                    TimeUnit.HOURS.toMinutes(hours), TimeUnit.MINUTES);
        }
        LOGGER.info("CrimxCloud is ready - 'help' lists all commands");
    }

    // missing template folders are created; empty ones are named, they are the usual setup mistake
    private void checkTemplates() throws IOException {
        java.util.List<String> empty = new java.util.ArrayList<>();
        for (String template : this.tasks.usedTemplates()) {
            Path folder = this.directory.resolve("templates").resolve(template).normalize();
            if (!folder.startsWith(this.directory.resolve("templates"))) {
                continue;
            }
            java.nio.file.Files.createDirectories(folder);
            try (java.util.stream.Stream<Path> files = java.nio.file.Files.list(folder)) {
                if (files.findAny().isEmpty()) {
                    empty.add(template);
                }
            }
        }
        if (!empty.isEmpty()) {
            LOGGER.warn("Empty templates (fill them before starting the servers): {}", String.join(", ", empty));
        }
    }

    private void runConsole() {
        try {
            this.console = new Console(this.directory, this.commands, this::shutdown);
        } catch (IOException exception) {
            LOGGER.error("The console could not be opened; stop the controller with Ctrl+C or SIGTERM", exception);
            return;
        }
        this.console.run();
    }

    /** Stops every server and the controller */
    public void shutdown() {
        this.stop();
        System.exit(0);
    }

    // runs once: from the shutdown command or the shutdown hook (Ctrl+C, SIGTERM)
    private void stop() {
        if (!this.stopped.compareAndSet(false, true)) {
            return;
        }
        LOGGER.info("Stopping CrimxCloud...");
        this.updates.shutdownNow();
        if (this.servers != null) {
            this.servers.shutdown();
        }
        if (this.panel != null) {
            this.panel.stop();
        }
        if (this.hub != null) {
            this.hub.stop();
        }
        LOGGER.info("CrimxCloud stopped");
        if (this.console != null) {
            this.console.close();
        }
    }

    /**
     * Downloads new builds of the software the tasks use (software.update-check-hours). Servers that
     * start afterwards use them; old builds beyond software.keep-builds go, unless a server runs on them.
     */
    public void checkForUpdates() {
        Set<Software> used = EnumSet.noneOf(Software.class);
        this.tasks.tasks().stream().map(Task::software).forEach(used::add);
        for (Software software : used) {
            if (software == Software.ASP && this.software.isAspPinned()) {
                continue;
            }
            try {
                SoftwareManager.Update update = this.software.update(software);
                if (update.downloaded()) {
                    LOGGER.info("New build {} - servers started from now on use it", update.file());
                }
                List<String> deleted = this.software.cleanUp(software, this.servers.jarsInUse());
                if (!deleted.isEmpty()) {
                    LOGGER.info("Deleted old builds: {}", String.join(", ", deleted));
                }
            } catch (IOException exception) {
                LOGGER.warn("Looking for a new {} build failed: {}", software.id(), exception.getMessage());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            } catch (RuntimeException exception) {
                // an unexpected API answer must not end the schedule
                LOGGER.warn("Looking for a new {} build failed", software.id(), exception);
            }
        }
    }

    // ---------------------------------------------------------------- access for commands, hub, panel

    public Path directory() {
        return this.directory;
    }

    public CloudConfig config() {
        return this.config;
    }

    /** Replaces the config (e.g. a new software version) and saves it */
    public void updateConfig(CloudConfig config) throws IOException {
        config.save(this.directory);
        this.config = config;
        this.software.setConfig(config);
    }

    public Secrets secrets() {
        return this.secrets;
    }

    public NetworkSettings network() {
        return this.network;
    }

    public TaskRepository tasks() {
        return this.tasks;
    }

    public SoftwareManager software() {
        return this.software;
    }

    public ServerManager servers() {
        return this.servers;
    }

    public Hub hub() {
        return this.hub;
    }

    public UserStore users() {
        return this.users;
    }

    public Panel panel() {
        return this.panel;
    }

    public CommandManager commands() {
        return this.commands;
    }

    public @Nullable Console console() {
        return this.console;
    }
}
