package de.fel1x.teamcrimx.cloud.protocol;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * What the controller hands a process it starts: hub address and token as environment variables,
 * everything else in {@value #DESCRIPTOR_FILE} in the working directory.
 *
 * @param hub   WebSocket address of the hub, e.g. {@code ws://127.0.0.1:7410/hub}
 * @param token shared secret, sent as {@code Authorization: Bearer} header
 */
public record CloudEnvironment(URI hub, String token, ServerDescriptor descriptor) {

    public static final String ENV_HUB = "CRIMX_CLOUD_HUB";
    public static final String ENV_TOKEN = "CRIMX_CLOUD_TOKEN";
    public static final String DESCRIPTOR_FILE = "crimx-cloud.json";

    /** @return {@code true} if this process was started by CrimxCloud */
    public static boolean isPresent() {
        String hub = System.getenv(ENV_HUB);
        return hub != null && !hub.isBlank();
    }

    /**
     * Reads the environment of this process.
     *
     * @throws IllegalStateException if the process was not started by CrimxCloud or the descriptor is missing
     */
    public static CloudEnvironment load() {
        String hub = System.getenv(ENV_HUB);
        String token = System.getenv(ENV_TOKEN);
        if (hub == null || hub.isBlank() || token == null || token.isBlank()) {
            throw new IllegalStateException("Not started by CrimxCloud (" + ENV_HUB + " / " + ENV_TOKEN + " missing)");
        }
        Path file = Path.of(DESCRIPTOR_FILE);
        try {
            ServerDescriptor descriptor = PacketCodec.gson().fromJson(Files.readString(file), ServerDescriptor.class);
            return new CloudEnvironment(URI.create(hub), token, descriptor);
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("Could not read " + file.toAbsolutePath(), exception);
        }
    }

    /** @return the value of an environment variable, {@code null} if unset or blank */
    public static @Nullable String env(String name) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? null : value;
    }
}
