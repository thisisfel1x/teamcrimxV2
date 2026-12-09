package de.fel1x.teamcrimx.cloud.config;

import de.fel1x.teamcrimx.cloud.task.Software;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code config.yml} of the controller. Missing values are added with their default on start.
 *
 * @param hubHost          address of the hub; keep 127.0.0.1, every process runs on this machine
 * @param serverPortStart  first port for Paper servers (bound to 127.0.0.1)
 * @param java             java executable for the servers, empty = the one running the controller
 * @param acceptEula       writes eula.txt with eula=true into every Paper server (Minecraft EULA)
 * @param maxParallelStarts servers starting at the same time; the others wait until one is ready
 * @param startTimeoutSeconds a server that is not ready after this long is killed (0 = never)
 * @param paperVersion     Minecraft version for Paper downloads
 * @param velocityVersion  Velocity version for downloads
 * @param userAgent        sent to the PaperMC and InfernalSuite download APIs; add a contact if you like
 * @param aspVersion       Minecraft version for AdvancedSlimePaper downloads
 * @param aspBranch        ASP branch to download, empty = like the InfernalSuite website (main, paper_upstream, develop)
 * @param updateCheckHours looks for new builds of the software in use this often (0 = only on 'software update')
 * @param keepBuilds       builds kept per software after an update (unused older ones are deleted)
 */
public record CloudConfig(String hubHost, int hubPort, String panelHost, int panelPort, int serverPortStart,
                          String java, boolean acceptEula, int maxParallelStarts, int startTimeoutSeconds, int stopTimeoutSeconds, String paperVersion,
                          String velocityVersion, String userAgent, List<String> paperFlags, List<String> velocityFlags,
                          String aspVersion, String aspBranch, int updateCheckHours, int keepBuilds) {

    public static final String FILE = "config.yml";

    private static final List<String> DEFAULT_PAPER_FLAGS = List.of(
            // flags recommended by PaperMC (G1); compact object headers (Java 25) save about a tenth of the heap
            "-XX:+UseCompactObjectHeaders", "-XX:+UseG1GC", "-XX:+ParallelRefProcEnabled", "-XX:MaxGCPauseMillis=200", "-XX:+UnlockExperimentalVMOptions",
            "-XX:+DisableExplicitGC", "-XX:+AlwaysPreTouch", "-XX:G1NewSizePercent=30", "-XX:G1MaxNewSizePercent=40",
            "-XX:G1HeapRegionSize=8M", "-XX:G1ReservePercent=20", "-XX:G1HeapWastePercent=5", "-XX:G1MixedGCCountTarget=4",
            "-XX:InitiatingHeapOccupancyPercent=15", "-XX:G1MixedGCLiveThresholdPercent=90",
            "-XX:G1RSetUpdatingPauseTimePercent=5", "-XX:SurvivorRatio=32", "-XX:+PerfDisableSharedMem",
            "-XX:MaxTenuringThreshold=1");
    private static final List<String> DEFAULT_VELOCITY_FLAGS = List.of(
            // flags recommended by the Velocity docs, plus compact object headers
            "-XX:+UseCompactObjectHeaders", "-XX:+UseG1GC", "-XX:G1HeapRegionSize=4M", "-XX:+UnlockExperimentalVMOptions", "-XX:+ParallelRefProcEnabled",
            "-XX:+AlwaysPreTouch", "-XX:MaxInlineLevel=15");

    /** Loads the config and writes it back with all defaults, so new options show up */
    public static CloudConfig load(Path directory) throws IOException {
        Path file = directory.resolve(FILE);
        Map<String, Object> root = Yaml.read(file);
        Map<String, Object> hub = Yaml.section(root, "hub");
        Map<String, Object> panel = Yaml.section(root, "panel");
        Map<String, Object> servers = Yaml.section(root, "servers");
        Map<String, Object> software = Yaml.section(root, "software");
        CloudConfig config = new CloudConfig(
                Yaml.string(hub, "host", "127.0.0.1"),
                Yaml.integer(hub, "port", 7410),
                Yaml.string(panel, "host", "127.0.0.1"),
                Yaml.integer(panel, "port", 7420),
                Yaml.integer(servers, "port-start", 30000),
                Yaml.string(servers, "java", ""),
                Yaml.bool(servers, "accept-eula", false),
                Yaml.integer(servers, "max-parallel-starts", 3),
                Yaml.integer(servers, "start-timeout-seconds", 300),
                Yaml.integer(servers, "stop-timeout-seconds", 30),
                Yaml.string(software, "paper-version", "26.3"),
                Yaml.string(software, "velocity-version", "4.3.1"),
                Yaml.string(software, "user-agent", "CrimxCloud/3.0"),
                servers.containsKey("paper-flags") ? Yaml.strings(servers, "paper-flags") : DEFAULT_PAPER_FLAGS,
                servers.containsKey("velocity-flags") ? Yaml.strings(servers, "velocity-flags") : DEFAULT_VELOCITY_FLAGS,
                Yaml.string(software, "asp-version", "26.3"),
                Yaml.string(software, "asp-branch", ""),
                Math.max(0, Yaml.integer(software, "update-check-hours", 6)),
                Math.max(1, Yaml.integer(software, "keep-builds", 3)));
        // written back every time, so new options show up with their default
        config.save(directory);
        return config;
    }

    public void save(Path directory) throws IOException {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("hub", new LinkedHashMap<>(Map.of("host", this.hubHost, "port", this.hubPort)));
        root.put("panel", new LinkedHashMap<>(Map.of("host", this.panelHost, "port", this.panelPort)));
        Map<String, Object> servers = new LinkedHashMap<>();
        servers.put("port-start", this.serverPortStart);
        servers.put("java", this.java);
        servers.put("accept-eula", this.acceptEula);
        servers.put("max-parallel-starts", this.maxParallelStarts);
        servers.put("start-timeout-seconds", this.startTimeoutSeconds);
        servers.put("stop-timeout-seconds", this.stopTimeoutSeconds);
        servers.put("paper-flags", this.paperFlags);
        servers.put("velocity-flags", this.velocityFlags);
        root.put("servers", servers);
        Map<String, Object> software = new LinkedHashMap<>();
        software.put("paper-version", this.paperVersion);
        software.put("velocity-version", this.velocityVersion);
        software.put("asp-version", this.aspVersion);
        software.put("asp-branch", this.aspBranch);
        software.put("update-check-hours", this.updateCheckHours);
        software.put("keep-builds", this.keepBuilds);
        software.put("user-agent", this.userAgent);
        root.put("software", software);
        Yaml.write(directory.resolve(FILE), root);
    }

    public CloudConfig withPaperVersion(String version) {
        return new CloudConfig(this.hubHost, this.hubPort, this.panelHost, this.panelPort, this.serverPortStart, this.java,
                this.acceptEula, this.maxParallelStarts, this.startTimeoutSeconds, this.stopTimeoutSeconds, version,
                this.velocityVersion, this.userAgent, this.paperFlags, this.velocityFlags, this.aspVersion, this.aspBranch,
                this.updateCheckHours, this.keepBuilds);
    }

    public CloudConfig withVelocityVersion(String version) {
        return new CloudConfig(this.hubHost, this.hubPort, this.panelHost, this.panelPort, this.serverPortStart, this.java,
                this.acceptEula, this.maxParallelStarts, this.startTimeoutSeconds, this.stopTimeoutSeconds, this.paperVersion,
                version, this.userAgent, this.paperFlags, this.velocityFlags, this.aspVersion, this.aspBranch,
                this.updateCheckHours, this.keepBuilds);
    }

    public CloudConfig withAspVersion(String version) {
        return new CloudConfig(this.hubHost, this.hubPort, this.panelHost, this.panelPort, this.serverPortStart, this.java,
                this.acceptEula, this.maxParallelStarts, this.startTimeoutSeconds, this.stopTimeoutSeconds, this.paperVersion,
                this.velocityVersion, this.userAgent, this.paperFlags, this.velocityFlags, version, this.aspBranch,
                this.updateCheckHours, this.keepBuilds);
    }

    /** @return the configured version of a downloadable software */
    public String versionOf(Software software) {
        return switch (software) {
            case PAPER -> this.paperVersion;
            case VELOCITY -> this.velocityVersion;
            case ASP -> this.aspVersion;
        };
    }

    /** @return the config with another version of a software */
    public CloudConfig withVersion(Software software, String version) {
        return switch (software) {
            case PAPER -> this.withPaperVersion(version);
            case VELOCITY -> this.withVelocityVersion(version);
            case ASP -> this.withAspVersion(version);
        };
    }
}
