package de.fel1x.teamcrimx.cloud.panel;

import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Logged in sessions (only in memory: a restart of the controller logs everybody out) and the
 * protection against guessing: an account is locked for a while after several failed logins, an
 * address after many.
 */
public final class SessionStore {

    private static final long IDLE_MILLIS = 30 * 60_000L;
    private static final long MAX_AGE_MILLIS = 12 * 60 * 60_000L;
    private static final int USER_FAILURES = 5;
    private static final long USER_LOCK_MILLIS = 15 * 60_000L;
    private static final int ADDRESS_FAILURES = 20;
    private static final long ADDRESS_WINDOW_MILLIS = 10 * 60_000L;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** @param csrf token every changing request has to send in {@code X-CSRF-Token} */
    public record Session(String user, Role role, String csrf, long createdAt, long lastSeen) {

        Session touch(long now) {
            return new Session(this.user, this.role, this.csrf, this.createdAt, now);
        }
    }

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> userFailures = new ConcurrentHashMap<>();
    private final Map<String, Long> lockedUntil = new ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> addressFailures = new ConcurrentHashMap<>();

    /** @return the token for the cookie; only its hash is kept */
    public String create(PanelUser user) {
        String token = randomToken();
        long now = System.currentTimeMillis();
        this.sessions.put(hash(token), new Session(user.name(), user.role(), randomToken(), now, now));
        return token;
    }

    /** @return the session of the token, {@code null} if unknown or expired; refreshes the idle time */
    public @Nullable Session get(@Nullable String token) {
        if (token == null || token.isEmpty() || token.length() > 128) {
            return null;
        }
        String key = hash(token);
        long now = System.currentTimeMillis();
        Session session = this.sessions.get(key);
        if (session == null) {
            return null;
        }
        if (now - session.lastSeen() > IDLE_MILLIS || now - session.createdAt() > MAX_AGE_MILLIS) {
            this.sessions.remove(key);
            return null;
        }
        Session touched = session.touch(now);
        this.sessions.put(key, touched);
        return touched;
    }

    public void remove(@Nullable String token) {
        if (token != null) {
            this.sessions.remove(hash(token));
        }
    }

    /** Ends every session of the user (password changed, account deleted) */
    public void removeUser(String user) {
        this.sessions.values().removeIf(session -> session.user().equalsIgnoreCase(user));
    }

    public void cleanUp() {
        long now = System.currentTimeMillis();
        this.sessions.values().removeIf(session -> now - session.lastSeen() > IDLE_MILLIS || now - session.createdAt() > MAX_AGE_MILLIS);
        this.lockedUntil.values().removeIf(until -> until < now);
        this.addressFailures.values().removeIf(failures -> {
            synchronized (failures) {
                failures.removeIf(time -> now - time > ADDRESS_WINDOW_MILLIS);
                return failures.isEmpty();
            }
        });
    }

    // ---------------------------------------------------------------- guessing

    public boolean isLocked(String user, String address) {
        long now = System.currentTimeMillis();
        if (this.lockedUntil.getOrDefault(user.toLowerCase(Locale.ROOT), 0L) > now) {
            return true;
        }
        Deque<Long> failures = this.addressFailures.get(address);
        if (failures == null) {
            return false;
        }
        synchronized (failures) {
            failures.removeIf(time -> now - time > ADDRESS_WINDOW_MILLIS);
            return failures.size() >= ADDRESS_FAILURES;
        }
    }

    public void failed(String user, String address) {
        long now = System.currentTimeMillis();
        String key = user.toLowerCase(Locale.ROOT);
        Deque<Long> failures = this.userFailures.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (failures) {
            failures.addLast(now);
            failures.removeIf(time -> now - time > USER_LOCK_MILLIS);
            if (failures.size() >= USER_FAILURES) {
                this.lockedUntil.put(key, now + USER_LOCK_MILLIS);
                failures.clear();
            }
        }
        Deque<Long> byAddress = this.addressFailures.computeIfAbsent(address, ignored -> new ArrayDeque<>());
        synchronized (byAddress) {
            byAddress.addLast(now);
        }
    }

    public void succeeded(String user) {
        this.userFailures.remove(user.toLowerCase(Locale.ROOT));
    }

    public void unlock(String user) {
        String key = user.toLowerCase(Locale.ROOT);
        this.lockedUntil.remove(key);
        this.userFailures.remove(key);
    }

    // ---------------------------------------------------------------- helper

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is part of every JDK", exception);
        }
    }
}
