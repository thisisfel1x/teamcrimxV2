package de.fel1x.teamcrimx.cloud.software;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.fel1x.teamcrimx.cloud.config.CloudConfig;
import de.fel1x.teamcrimx.cloud.task.Software;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

/**
 * Server jars in {@code software/}. Paper and Velocity come from the PaperMC download API (only
 * stable builds), AdvancedSlimePaper from the InfernalSuite build API (branch from the config);
 * every download is checked against its SHA-256. A file {@code software/asp.jar} pins an ASP build
 * of the admin instead.
 * <p>
 * Paper based jars (Paperclip) patch the Minecraft server on their first start. That happens once
 * per build in {@code software/cache/<jar>/}, and every server uses that folder
 * ({@code -DbundlerRepoDir}), so a new server starts without patching.
 */
public final class SoftwareManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(SoftwareManager.class);
    private static final String PAPER_API = "https://fill.papermc.io/v3/projects/";
    private static final String ASP_API = "https://api.infernalsuite.com/v1/projects/asp/";
    /** the jar an admin puts there to pin an ASP build */
    private static final String PINNED_ASP = "asp.jar";
    /** ASP branches in the order the InfernalSuite website prefers them */
    private static final List<String> ASP_BRANCHES = List.of("main", "paper_upstream", "develop");
    private static final Pattern JAR_NAME = Pattern.compile("[A-Za-z0-9._\\-]+\\.jar");
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9\\-]{1,64}");
    private static final Pattern BUILD = Pattern.compile("-(\\d+)\\.jar$");

    private final Path folder;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private volatile CloudConfig config;

    public SoftwareManager(Path directory, CloudConfig config) {
        this.folder = directory.resolve("software");
        this.config = config;
    }

    public void setConfig(CloudConfig config) {
        this.config = config;
    }

    /** Running a server: the jar plus the folder for its patched files, if it is a Paperclip jar */
    public record Prepared(Path jar, @Nullable Path bundlerRepo) {
    }

    /**
     * Result of an update
     *
     * @param file       name of the newest build in {@code software/}
     * @param downloaded whether it was downloaded just now (otherwise it was there already)
     */
    public record Update(String file, boolean downloaded) {
    }

    /**
     * @return the jar for the software, downloaded (and patched) first if needed
     * @throws IOException if it is missing and cannot be downloaded
     */
    public synchronized Prepared prepare(Software software, String java) throws IOException, InterruptedException {
        Path jar = switch (software) {
            case ASP -> {
                Path pinned = this.folder.resolve(PINNED_ASP);
                yield Files.isRegularFile(pinned) ? pinned : this.localOrDownload(software);
            }
            case PAPER, VELOCITY -> this.localOrDownload(software);
        };
        if (software.isProxy() || !isPaperclip(jar)) {
            return new Prepared(jar, null);
        }
        return new Prepared(jar, this.patch(jar, java));
    }

    /**
     * Looks up the newest build of the configured version and downloads it if it is not there yet.
     * Servers that start afterwards use it; running ones keep theirs.
     */
    public synchronized Update update(Software software) throws IOException, InterruptedException {
        if (!software.isDownloadable()) {
            throw new IOException(software.id() + " wird nicht heruntergeladen");
        }
        Downloaded result = this.download(software);
        return new Update(result.jar.getFileName().toString(), result.downloaded);
    }

    /** @return whether an admin pinned an ASP build with {@code software/asp.jar} */
    public boolean isAspPinned() {
        return Files.isRegularFile(this.folder.resolve(PINNED_ASP));
    }

    /** @return the jars in {@code software/} */
    public List<String> installed() throws IOException {
        Files.createDirectories(this.folder);
        try (Stream<Path> files = Files.list(this.folder)) {
            return files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".jar")).sorted().toList();
        }
    }

    /**
     * Deletes old builds of a software (and their patched files), keeping the newest
     * {@code keep-builds} and every jar a running server uses.
     *
     * @return names of the deleted jars
     */
    public synchronized List<String> cleanUp(Software software, Set<Path> inUse) throws IOException {
        List<Path> builds = this.localBuilds(software);
        List<String> deleted = new ArrayList<>();
        Set<Path> used = inUse.stream().map(path -> path.toAbsolutePath().normalize()).collect(Collectors.toSet());
        for (int i = this.config.keepBuilds(); i < builds.size(); i++) {
            Path jar = builds.get(i);
            if (used.contains(jar.toAbsolutePath().normalize())) {
                continue;
            }
            String name = jar.getFileName().toString();
            Files.deleteIfExists(jar);
            deleteTree(this.cacheOf(jar));
            deleted.add(name);
        }
        return deleted;
    }

    // ---------------------------------------------------------------- local builds

    // file name prefix of the configured version: paper-26.3-, velocity-4.3.1-, asp-26.3-[branch-]
    private String prefixOf(Software software) {
        CloudConfig config = this.config;
        return switch (software) {
            case PAPER -> "paper-" + config.paperVersion() + "-";
            case VELOCITY -> "velocity-" + config.velocityVersion() + "-";
            case ASP -> "asp-" + config.aspVersion() + "-" + (config.aspBranch().isBlank() ? "" : safe(config.aspBranch()) + "-");
        };
    }

    /** @return the downloaded builds of the configured version, newest first */
    private List<Path> localBuilds(Software software) throws IOException {
        Files.createDirectories(this.folder);
        String prefix = this.prefixOf(software);
        try (Stream<Path> files = Files.list(this.folder)) {
            return files.filter(file -> {
                        String name = file.getFileName().toString();
                        return name.startsWith(prefix) && BUILD.matcher(name).find();
                    })
                    .sorted(Comparator.comparingLong(SoftwareManager::buildNumber).reversed())
                    .toList();
        }
    }

    // the newest local build of the configured version, otherwise a download
    private Path localOrDownload(Software software) throws IOException, InterruptedException {
        List<Path> builds = this.localBuilds(software);
        return builds.isEmpty() ? this.download(software).jar : builds.getFirst();
    }

    // ---------------------------------------------------------------- download

    private record Downloaded(Path jar, boolean downloaded) {
    }

    private Downloaded download(Software software) throws IOException, InterruptedException {
        return switch (software) {
            case PAPER -> this.downloadPaper("paper", this.config.paperVersion());
            case VELOCITY -> this.downloadPaper("velocity", this.config.velocityVersion());
            case ASP -> this.downloadAsp(this.config.aspVersion(), this.config.aspBranch());
        };
    }

    private Downloaded downloadPaper(String project, String version) throws IOException, InterruptedException {
        LOGGER.info("Looking up the newest stable {} build for {}", project, version);
        JsonObject build = JsonParser.parseString(this.get(PAPER_API + project + "/versions/" + version + "/builds/latest",
                HttpResponse.BodyHandlers.ofString())).getAsJsonObject();
        if (!"STABLE".equalsIgnoreCase(build.get("channel").getAsString())) {
            throw new IOException("Der neueste Build von " + project + " " + version + " ist nicht stabil ("
                    + build.get("channel").getAsString() + ")");
        }
        JsonObject download = build.getAsJsonObject("downloads").getAsJsonObject("server:default");
        String name = download.get("name").getAsString();
        String url = download.get("url").getAsString();
        String sha256 = download.getAsJsonObject("checksums").get("sha256").getAsString();
        if (!JAR_NAME.matcher(name).matches() || !url.startsWith("https://")) {
            throw new IOException("Unerwartete Antwort der Download-API: " + name + " / " + url);
        }
        return this.fetch(url, name, sha256);
    }

    /*
     * The InfernalSuite API (as used by its website): /branches lists the branches per Minecraft
     * version, /mcVersion/<version> all builds of that version with their files and checksums.
     */
    private Downloaded downloadAsp(String version, String configuredBranch) throws IOException, InterruptedException {
        JsonObject branches = JsonParser.parseString(this.get(ASP_API + "branches", HttpResponse.BodyHandlers.ofString()))
                .getAsJsonObject();
        if (!branches.has(version) || !branches.get(version).isJsonArray()) {
            throw new IOException("Für " + version + " gibt es keine AdvancedSlimePaper-Builds");
        }
        List<String> available = new ArrayList<>();
        branches.getAsJsonArray(version).forEach(element -> available.add(element.getAsString()));
        String branch = this.chooseAspBranch(available, configuredBranch, version);
        LOGGER.info("Looking up the newest AdvancedSlimePaper build for {} ({})", version, branch);

        JsonArray builds = JsonParser.parseString(this.get(ASP_API + "mcVersion/" + version, HttpResponse.BodyHandlers.ofString()))
                .getAsJsonArray();
        JsonObject newest = null;
        for (JsonElement element : builds) {
            JsonObject build = element.getAsJsonObject();
            if (branch.equals(build.get("branch").getAsString())
                    && (newest == null || build.get("date").getAsLong() > newest.get("date").getAsLong())) {
                newest = build;
            }
        }
        if (newest == null) {
            throw new IOException("Kein AdvancedSlimePaper-Build für " + version + " auf " + branch);
        }
        JsonObject server = null;
        for (JsonElement element : newest.getAsJsonArray("files")) {
            String fileName = element.getAsJsonObject().get("fileName").getAsString();
            if (fileName.endsWith(".jar") && fileName.contains("server")) {
                server = element.getAsJsonObject();
                break;
            }
        }
        if (server == null) {
            throw new IOException("Der AdvancedSlimePaper-Build " + newest.get("id").getAsString() + " hat keine Server-Jar");
        }
        String buildId = newest.get("id").getAsString();
        String fileId = server.get("id").getAsString();
        if (!ID.matcher(buildId).matches() || !ID.matcher(fileId).matches()) {
            throw new IOException("Unerwartete Antwort der InfernalSuite-API: " + buildId + " / " + fileId);
        }
        // every build is called asp-server.jar - version, branch and build date tell them apart
        String name = "asp-" + version + "-" + safe(branch) + "-" + newest.get("date").getAsLong() + ".jar";
        if (!JAR_NAME.matcher(name).matches()) {
            throw new IOException("Unerwarteter Name für den AdvancedSlimePaper-Build: " + name);
        }
        return this.fetch(ASP_API + buildId + "/download/" + fileId, name, server.get("sha256Hash").getAsString());
    }

    private String chooseAspBranch(List<String> available, String configured, String version) throws IOException {
        if (!configured.isBlank()) {
            if (!available.contains(configured)) {
                throw new IOException("AdvancedSlimePaper " + version + " hat keinen Branch " + configured
                        + " (vorhanden: " + String.join(", ", available) + ")");
            }
            return configured;
        }
        for (String preferred : ASP_BRANCHES) {
            if (available.contains(preferred)) {
                return preferred;
            }
        }
        throw new IOException("AdvancedSlimePaper " + version + " hat nur experimentelle Branches ("
                + String.join(", ", available) + ") - wähle einen mit software.asp-branch");
    }

    // downloads into a temporary file, checks the checksum and moves it into place
    private Downloaded fetch(String url, String name, String sha256) throws IOException, InterruptedException {
        Path target = this.folder.resolve(name);
        if (Files.isRegularFile(target) && sha256.equalsIgnoreCase(sha256(target))) {
            return new Downloaded(target, false);
        }
        Files.createDirectories(this.folder);
        LOGGER.info("Downloading {}", name);
        Path temp = Files.createTempFile(this.folder, name, ".part");
        try {
            try (InputStream in = this.get(url, HttpResponse.BodyHandlers.ofInputStream())) {
                Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
            }
            String actual = sha256(temp);
            if (!sha256.equalsIgnoreCase(actual)) {
                throw new IOException("Prüfsumme von " + name + " stimmt nicht (" + actual + ")");
            }
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temp);
        }
        LOGGER.info("Downloaded {}", name);
        return new Downloaded(target, true);
    }

    private <T> T get(String url, HttpResponse.BodyHandler<T> handler) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(5))
                .header("User-Agent", this.config.userAgent()).GET().build();
        HttpResponse<T> response = this.http.send(request, handler);
        if (response.statusCode() != 200) {
            if (response.body() instanceof AutoCloseable closeable) {
                try {
                    closeable.close();
                } catch (Exception ignored) {
                    // the request failed anyway
                }
            }
            throw new IOException("HTTP " + response.statusCode() + " von " + url);
        }
        return response.body();
    }

    // ---------------------------------------------------------------- patching

    private Path cacheOf(Path jar) {
        String name = jar.getFileName().toString();
        return this.folder.resolve("cache").resolve(name.substring(0, name.length() - ".jar".length()));
    }

    private Path patch(Path jar, String java) throws IOException, InterruptedException {
        String name = jar.getFileName().toString();
        Path cache = this.cacheOf(jar);
        Path marker = cache.resolve(".patched");
        if (Files.exists(marker)) {
            return cache;
        }
        Files.createDirectories(cache);
        LOGGER.info("Patching {} once for all servers...", name);
        Process process = new ProcessBuilder(java, "-DbundlerRepoDir=" + cache.toAbsolutePath(), "-Dpaperclip.patchonly=true",
                "-jar", jar.toAbsolutePath().toString())
                .directory(cache.toFile())
                .redirectErrorStream(true)
                .redirectOutput(cache.resolve("patch.log").toFile())
                .start();
        if (!process.waitFor(10, TimeUnit.MINUTES)) {
            process.destroyForcibly();
            throw new IOException("Patchen von " + name + " dauert zu lange, siehe " + cache.resolve("patch.log"));
        }
        if (process.exitValue() != 0) {
            throw new IOException("Patchen von " + name + " fehlgeschlagen, siehe " + cache.resolve("patch.log"));
        }
        Files.writeString(marker, name);
        return cache;
    }

    // Paperclip jars (Paper and its forks) contain the patcher; others are started as they are
    private static boolean isPaperclip(Path jar) throws IOException {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            return zip.getEntry("io/papermc/paperclip/Paperclip.class") != null;
        }
    }

    // build number (Paper, Velocity) or build date (ASP) at the end of the file name
    private static long buildNumber(Path file) {
        Matcher matcher = BUILD.matcher(file.getFileName().toString());
        return matcher.find() ? Long.parseLong(matcher.group(1)) : -1;
    }

    private static void deleteTree(Path folder) throws IOException {
        if (!Files.exists(folder)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(folder)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    // branch names like dev/26.3 as part of a file name
    private static String safe(String branch) {
        return branch.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._\\-]", "_");
    }

    private static String sha256(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) > 0) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is part of every JDK", exception);
        }
    }
}
