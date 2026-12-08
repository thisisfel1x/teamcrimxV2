package de.fel1x.teamcrimx.cloud.software;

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
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

/**
 * Server jars in {@code software/}. Paper and Velocity come from the PaperMC download API (only
 * stable builds, SHA-256 checked); AdvancedSlimePaper is put there by the admin as {@code asp.jar}.
 * <p>
 * Paper based jars (Paperclip) patch the Minecraft server on their first start. That happens once
 * per build in {@code software/cache/<jar>/}, and every server uses that folder
 * ({@code -DbundlerRepoDir}), so a new server starts without patching.
 */
public final class SoftwareManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(SoftwareManager.class);
    private static final String API = "https://fill.papermc.io/v3/projects/";
    private static final Pattern JAR_NAME = Pattern.compile("[A-Za-z0-9._\\-]+\\.jar");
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
     * @return the jar for the software, downloaded (and patched) first if needed
     * @throws IOException if it is missing and cannot be downloaded
     */
    public synchronized Prepared prepare(Software software, String java) throws IOException, InterruptedException {
        Path jar = switch (software) {
            case ASP -> {
                Path file = this.folder.resolve("asp.jar");
                if (!Files.isRegularFile(file)) {
                    throw new IOException("software/asp.jar fehlt - lege die AdvancedSlimePaper-Jar dort ab");
                }
                yield file;
            }
            case PAPER -> this.localOrDownload("paper", this.config.paperVersion());
            case VELOCITY -> this.localOrDownload("velocity", this.config.velocityVersion());
        };
        if (software.isProxy() || !isPaperclip(jar)) {
            return new Prepared(jar, null);
        }
        return new Prepared(jar, this.patch(jar, java));
    }

    /**
     * Downloads the newest stable build of the configured version, even if one exists.
     *
     * @return file name of the build
     */
    public synchronized String update(Software software) throws IOException, InterruptedException {
        if (!software.isDownloadable()) {
            throw new IOException(software.id() + " wird nicht heruntergeladen");
        }
        String version = software == Software.PAPER ? this.config.paperVersion() : this.config.velocityVersion();
        return this.download(software.id(), version).getFileName().toString();
    }

    /** @return the jars in {@code software/} */
    public List<String> installed() throws IOException {
        Files.createDirectories(this.folder);
        try (Stream<Path> files = Files.list(this.folder)) {
            return files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".jar")).sorted().toList();
        }
    }

    // ---------------------------------------------------------------- download

    // the newest local build of the version, otherwise a download
    private Path localOrDownload(String project, String version) throws IOException, InterruptedException {
        Files.createDirectories(this.folder);
        String prefix = project + "-" + version + "-";
        try (Stream<Path> files = Files.list(this.folder)) {
            Path newest = files.filter(file -> {
                        String name = file.getFileName().toString();
                        return name.startsWith(prefix) && BUILD.matcher(name).find();
                    })
                    .max(Comparator.comparingInt(SoftwareManager::buildNumber)).orElse(null);
            if (newest != null) {
                return newest;
            }
        }
        return this.download(project, version);
    }

    private Path download(String project, String version) throws IOException, InterruptedException {
        LOGGER.info("Looking up the newest stable {} build for {}", project, version);
        JsonObject build = JsonParser.parseString(this.get(API + project + "/versions/" + version + "/builds/latest",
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
        Path target = this.folder.resolve(name);
        if (Files.isRegularFile(target) && sha256.equalsIgnoreCase(sha256(target))) {
            return target;
        }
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
        return target;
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

    private Path patch(Path jar, String java) throws IOException, InterruptedException {
        String name = jar.getFileName().toString();
        Path cache = this.folder.resolve("cache").resolve(name.substring(0, name.length() - ".jar".length()));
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

    private static int buildNumber(Path file) {
        Matcher matcher = BUILD.matcher(file.getFileName().toString());
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : -1;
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
