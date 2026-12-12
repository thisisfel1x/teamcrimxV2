package de.fel1x.teamcrimx.cloud.server;

import de.fel1x.teamcrimx.cloud.Secrets;
import de.fel1x.teamcrimx.cloud.config.CloudConfig;
import de.fel1x.teamcrimx.cloud.config.Yaml;
import de.fel1x.teamcrimx.cloud.protocol.CloudEnvironment;
import de.fel1x.teamcrimx.cloud.protocol.PacketCodec;
import de.fel1x.teamcrimx.cloud.protocol.ServerDescriptor;
import de.fel1x.teamcrimx.cloud.task.Names;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Builds the folder of a server: templates, generated configs (port, forwarding), EULA and the
 * descriptor for the plugins. Also copies a server back into a template.
 */
final class ServerFiles {

    private static final Logger LOGGER = LoggerFactory.getLogger(ServerFiles.class);
    /** never copied back into a template: generated, downloaded or runtime files */
    private static final Set<String> NOT_IN_TEMPLATES = Set.of("logs", "cache", "libraries", "versions", "crash-reports",
            "debug", CloudEnvironment.DESCRIPTOR_FILE, CloudServer.PID_FILE, "session.lock", "forwarding.secret", "eula.txt");
    private static final Pattern TOML_BIND = Pattern.compile("(?m)^bind\\s*=.*$");
    private static final Pattern TOML_FORWARDING_MODE = Pattern.compile("(?m)^player-info-forwarding-mode\\s*=.*$");
    private static final Pattern TOML_SECRET_FILE = Pattern.compile("(?m)^forwarding-secret-file\\s*=.*$");

    private final Path templates;
    private final CloudConfig config;
    private final Secrets secrets;

    ServerFiles(Path directory, CloudConfig config, Secrets secrets) {
        this.templates = directory.resolve("templates");
        this.config = config;
        this.secrets = secrets;
    }

    /**
     * Fills the folder of a server.
     *
     * @param copyTemplates {@code false} for a static server that already has its folder
     */
    void prepare(CloudServer server, List<String> templateNames, boolean copyTemplates) throws IOException {
        server.setRestartWhenConnected(false);
        Path folder = server.directory();
        Files.createDirectories(folder);
        if (copyTemplates) {
            for (String template : templateNames) {
                Path source = this.template(template);
                if (Files.isDirectory(source)) {
                    copyTree(source, folder, path -> true);
                } else {
                    LOGGER.warn("Template {} of {} does not exist (templates/{})", template, server.name(), template);
                }
            }
        }
        ServerDescriptor descriptor = new ServerDescriptor(server.name(), server.task().name(), server.taskServiceId(),
                server.groups(), server.task().lobby(), server.startProperties());
        Files.writeString(folder.resolve(CloudEnvironment.DESCRIPTOR_FILE), PacketCodec.gson().toJson(descriptor));
        if (server.task().isProxy()) {
            this.prepareVelocity(server);
        } else {
            this.preparePaper(server);
        }
    }

    // ---------------------------------------------------------------- Paper

    private void preparePaper(CloudServer server) throws IOException {
        Path folder = server.directory();
        Map<String, String> properties = readProperties(folder.resolve("server.properties"));
        properties.put("server-ip", "127.0.0.1");
        properties.put("server-port", String.valueOf(server.port()));
        // the proxy authenticates players, Paper trusts its forwarding (secret below)
        properties.put("online-mode", "false");
        // Paper 26.3 writes white-list=true into a new server.properties; access is checked at the proxy
        // (maintenance), a template that wants a whitelist sets the key itself
        properties.putIfAbsent("white-list", "false");
        writeProperties(folder.resolve("server.properties"), properties);

        Path paperGlobal = folder.resolve("config").resolve("paper-global.yml");
        Map<String, Object> global = Yaml.read(paperGlobal);
        Map<String, Object> proxies = Yaml.section(global, "proxies");
        Map<String, Object> velocity = Yaml.section(proxies, "velocity");
        velocity.put("enabled", true);
        velocity.put("online-mode", true);
        velocity.put("secret", this.secrets.forwardingSecret());
        proxies.put("velocity", velocity);
        global.put("proxies", proxies);
        Yaml.write(paperGlobal, global);

        if (this.config.acceptEula()) {
            Files.writeString(folder.resolve("eula.txt"), "eula=true\n");
        }
    }

    // ---------------------------------------------------------------- Velocity

    private void prepareVelocity(CloudServer server) throws IOException {
        Path folder = server.directory();
        Files.writeString(folder.resolve("forwarding.secret"), this.secrets.forwardingSecret());
        Path config = folder.resolve("velocity.toml");
        if (!Files.isRegularFile(config)) {
            // Velocity writes its default config on the first start; the controller restarts it once it is up
            LOGGER.info("{} has no velocity.toml yet - it is restarted once Velocity has written its default config", server.name());
            server.setRestartWhenConnected(true);
            return;
        }
        String toml = Files.readString(config);
        toml = replaceOrAppend(toml, TOML_BIND, "bind = \"0.0.0.0:" + server.port() + "\"");
        toml = replaceOrAppend(toml, TOML_FORWARDING_MODE, "player-info-forwarding-mode = \"MODERN\"");
        toml = replaceOrAppend(toml, TOML_SECRET_FILE, "forwarding-secret-file = \"forwarding.secret\"");
        Files.writeString(config, toml);
    }

    // top level keys only: they stand before the first [table]
    private static String replaceOrAppend(String toml, Pattern key, String line) {
        if (key.matcher(toml).find()) {
            return key.matcher(toml).replaceFirst(java.util.regex.Matcher.quoteReplacement(line));
        }
        return line + "\n" + toml;
    }

    // ---------------------------------------------------------------- templates

    Path template(String name) throws IOException {
        if (!Names.isValidTemplate(name)) {
            throw new IOException("Ungültiger Template-Name: " + name);
        }
        Path path = this.templates.resolve(name).normalize();
        if (!path.startsWith(this.templates.normalize())) {
            throw new IOException("Ungültiger Template-Name: " + name);
        }
        return path;
    }

    /** Creates the folder of a template if it is missing */
    void createTemplate(String name) throws IOException {
        Files.createDirectories(this.template(name));
    }

    /**
     * Copies the folder of a server into a template, without logs, caches and generated files.
     * <p>
     * What the server got from its other templates (e.g. the jars and configs of {@code global/paper})
     * stays out, unless the target template has it as well: a copy there would shadow every later
     * update of the other template.
     *
     * @param otherTemplates the other templates of the server's task
     */
    void copyToTemplate(CloudServer server, String template, List<String> otherTemplates) throws IOException {
        Path target = this.template(template);
        Files.createDirectories(target);
        List<Path> others = new ArrayList<>();
        for (String name : otherTemplates) {
            Path other = this.template(name);
            if (!name.equals(template) && Files.isDirectory(other)) {
                others.add(other);
            }
        }
        Path source = server.directory();
        copyTree(source, target, path -> {
            Path relative = source.relativize(path);
            if (relative.getNameCount() == 0) {
                return true;
            }
            if (NOT_IN_TEMPLATES.contains(relative.getName(0).toString())) {
                return false;
            }
            // whole plugin folders (config, downloaded libraries) and single files of another template
            boolean pluginFolder = relative.getNameCount() == 2 && relative.getName(0).toString().equals("plugins")
                    && Files.isDirectory(path);
            if ((pluginFolder || Files.isRegularFile(path)) && !Files.exists(target.resolve(relative.toString()))) {
                for (Path other : others) {
                    if (Files.exists(other.resolve(relative.toString()))) {
                        return false;
                    }
                }
            }
            return true;
        });
    }

    // ---------------------------------------------------------------- helper

    private interface PathFilter {
        boolean accept(Path path);
    }

    private static void copyTree(Path source, Path target, PathFilter filter) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attributes) throws IOException {
                if (!filter.accept(dir)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                Files.createDirectories(target.resolve(source.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                // links are not followed: a template must not reach outside its folder
                if (filter.accept(file) && attributes.isRegularFile()) {
                    Files.copy(file, target.resolve(source.relativize(file).toString()), StandardCopyOption.REPLACE_EXISTING);
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    static void deleteTree(Path folder) throws IOException {
        if (!Files.exists(folder)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(folder)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static Map<String, String> readProperties(Path file) throws IOException {
        Map<String, String> properties = new LinkedHashMap<>();
        if (!Files.isRegularFile(file)) {
            return properties;
        }
        for (String line : Files.readAllLines(file)) {
            int separator = line.indexOf('=');
            if (!line.startsWith("#") && separator > 0) {
                properties.put(line.substring(0, separator).trim(), line.substring(separator + 1).trim());
            }
        }
        return properties;
    }

    private static void writeProperties(Path file, Map<String, String> properties) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("# written by CrimxCloud - server-ip, server-port and online-mode are set on every start");
        properties.forEach((key, value) -> lines.add(key + "=" + value));
        Files.write(file, lines);
    }
}
