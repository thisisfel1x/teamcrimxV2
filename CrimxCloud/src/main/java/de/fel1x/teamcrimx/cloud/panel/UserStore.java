package de.fel1x.teamcrimx.cloud.panel;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import de.fel1x.teamcrimx.cloud.task.Names;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Accounts of the web panel in {@code panel-users.json}, readable only by the owner */
public final class UserStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MIN_PASSWORD_LENGTH = 10;

    private final Path file;
    private final Map<String, PanelUser> users = new ConcurrentHashMap<>();

    public UserStore(Path directory) {
        this.file = directory.resolve("panel-users.json");
    }

    public void load() throws IOException {
        if (!Files.isRegularFile(this.file)) {
            return;
        }
        List<PanelUser> loaded = GSON.fromJson(Files.readString(this.file), new TypeToken<List<PanelUser>>() { }.getType());
        if (loaded != null) {
            loaded.stream().filter(user -> user != null && user.name() != null && user.role() != null && user.passwordHash() != null)
                    .forEach(user -> this.users.put(key(user.name()), user));
        }
    }

    public @Nullable PanelUser get(String name) {
        return name != null ? this.users.get(key(name)) : null;
    }

    public List<PanelUser> all() {
        return this.users.values().stream().sorted(Comparator.comparing(PanelUser::name, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    public boolean isEmpty() {
        return this.users.isEmpty();
    }

    /**
     * @throws IllegalArgumentException if name or password are not allowed or the user exists
     */
    public synchronized PanelUser create(String name, String password, Role role) throws IOException {
        if (!Names.isValid(name)) {
            throw new IllegalArgumentException("Ungültiger Name: nur Buchstaben, Ziffern, _ und -, höchstens 32 Zeichen");
        }
        if (this.get(name) != null) {
            throw new IllegalArgumentException("Das Konto " + name + " gibt es schon");
        }
        checkPassword(password);
        PanelUser user = new PanelUser(name, role, PasswordHasher.hash(password), null, 0L);
        this.users.put(key(name), user);
        this.save();
        return user;
    }

    public synchronized void update(PanelUser user) throws IOException {
        this.users.put(key(user.name()), user);
        this.save();
    }

    public synchronized boolean delete(String name) throws IOException {
        boolean removed = this.users.remove(key(name)) != null;
        if (removed) {
            this.save();
        }
        return removed;
    }

    public static void checkPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Das Passwort braucht mindestens " + MIN_PASSWORD_LENGTH + " Zeichen");
        }
        if (password.length() > 256) {
            throw new IllegalArgumentException("Das Passwort ist zu lang");
        }
    }

    private void save() throws IOException {
        Path parent = this.file.toAbsolutePath().getParent();
        Path temp = Files.createTempFile(parent, "panel-users", ".tmp");
        try {
            Files.setPosixFilePermissions(temp, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException ignored) {
            // not a POSIX file system - the folder permissions apply
        }
        Files.writeString(temp, GSON.toJson(new ArrayList<>(this.all())));
        Files.move(temp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
