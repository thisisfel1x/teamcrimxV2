package de.fel1x.teamcrimx.cloud;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Secrets of the network, generated once and kept in files only the owner can read:
 * {@code hub.token} (servers and proxy authenticate at the hub) and {@code forwarding.secret}
 * (Velocity modern forwarding). They survive a restart of the controller, so static servers and
 * templates keep working with the same forwarding secret.
 */
public record Secrets(String hubToken, String forwardingSecret) {

    public static Secrets load(Path directory) throws IOException {
        return new Secrets(readOrCreate(directory.resolve("hub.token")), readOrCreate(directory.resolve("forwarding.secret")));
    }

    private static String readOrCreate(Path file) throws IOException {
        if (Files.isRegularFile(file)) {
            String value = Files.readString(file).trim();
            if (value.length() >= 32) {
                return value;
            }
        }
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Files.writeString(file, value);
        try {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException ignored) {
            // not a POSIX file system (Windows) - the folder permissions apply
        }
        return value;
    }
}
