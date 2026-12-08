package de.fel1x.teamcrimx.cloud.panel;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import de.fel1x.teamcrimx.cloud.CrimxCloud;
import de.fel1x.teamcrimx.cloud.command.CommandSource;
import de.fel1x.teamcrimx.cloud.hub.ChatJson;
import de.fel1x.teamcrimx.cloud.protocol.PacketCodec;
import de.fel1x.teamcrimx.cloud.protocol.PlayerSnapshot;
import de.fel1x.teamcrimx.cloud.protocol.ServerState;
import de.fel1x.teamcrimx.cloud.server.CloudServer;
import de.fel1x.teamcrimx.cloud.task.Software;
import de.fel1x.teamcrimx.cloud.task.Task;
import io.javalin.Javalin;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;
import io.javalin.http.ForbiddenResponse;
import io.javalin.http.Handler;
import io.javalin.http.HttpResponseException;
import io.javalin.http.NotFoundResponse;
import io.javalin.http.UnauthorizedResponse;
import io.javalin.http.staticfiles.Location;
import io.javalin.json.JsonMapper;
import io.javalin.websocket.WsContext;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * The web panel: static files from the jar ({@code /panel}), a JSON API under {@code /api} and
 * live data over {@code /api/live}. Listens on 127.0.0.1 only; from outside it is reached through a
 * reverse proxy with HTTPS or an SSH tunnel.
 * <p>
 * Every API call needs a session (cookie {@code HttpOnly}, {@code SameSite=Strict}); changing calls
 * also need the CSRF token of the session and the admin role.
 */
public final class Panel {

    private static final Logger LOGGER = LoggerFactory.getLogger(Panel.class);
    private static final Gson GSON = PacketCodec.gson();
    private static final String COOKIE = "crimx_session";
    private static final String SESSION_ATTRIBUTE = "crimx-session";
    private static final int COOKIE_MAX_AGE = 12 * 60 * 60;
    private static final Map<String, String> SECURITY_HEADERS = Map.of(
            "Content-Security-Policy", "default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:; "
                    + "connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'; object-src 'none'",
            "X-Content-Type-Options", "nosniff",
            "X-Frame-Options", "DENY",
            "Referrer-Policy", "no-referrer",
            "Cross-Origin-Opener-Policy", "same-origin",
            "Cross-Origin-Resource-Policy", "same-origin",
            "Permissions-Policy", "camera=(), microphone=(), geolocation=()");

    private final CrimxCloud cloud;
    private final UserStore users;
    private final SessionStore sessions = new SessionStore();
    private final Map<String, LiveClient> live = new ConcurrentHashMap<>();
    /** every Argon2id check takes 64 MiB - a flood of logins must not eat the memory */
    private final java.util.concurrent.Semaphore hashing = new java.util.concurrent.Semaphore(2);
    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().name("panel").daemon().factory());
    private @Nullable Javalin app;

    public Panel(CrimxCloud cloud, UserStore users) {
        this.cloud = cloud;
        this.users = users;
    }

    public void start() {
        String host = this.cloud.config().panelHost();
        int port = this.cloud.config().panelPort();
        if (port <= 0) {
            LOGGER.info("Web panel disabled (panel.port <= 0)");
            return;
        }
        this.app = Javalin.create(config -> {
            config.startup.showJavalinBanner = false;
            config.startup.showOldJavalinVersionWarning = false;
            config.concurrency.useVirtualThreads = true;
            config.http.maxRequestSize = 64 * 1024L;
            config.jsonMapper(new JsonMapper() {
                @Override
                public String toJsonString(Object object, Type type) {
                    return GSON.toJson(object, type);
                }

                @Override
                public <T> T fromJsonString(String json, Type type) {
                    return GSON.fromJson(json, type);
                }
            });
            config.staticFiles.add(files -> {
                files.hostedPath = "/";
                files.directory = "/panel";
                files.location = Location.CLASSPATH;
                files.headers = SECURITY_HEADERS;
            });
            config.jetty.modifyWebSocketServletFactory(factory -> factory.setMaxTextMessageSize(16 * 1024));

            config.routes.before(ctx -> SECURITY_HEADERS.forEach(ctx::header));
            config.routes.before("/api/*", ctx -> ctx.header("Cache-Control", "no-store"));
            config.routes.exception(HttpResponseException.class, (exception, ctx) ->
                    ctx.status(exception.getStatus()).json(Map.of("error", exception.getMessage())));
            config.routes.exception(IllegalArgumentException.class, (exception, ctx) ->
                    ctx.status(400).json(Map.of("error", exception.getMessage())));
            config.routes.exception(IllegalStateException.class, (exception, ctx) ->
                    ctx.status(409).json(Map.of("error", exception.getMessage())));
            config.routes.exception(Exception.class, (exception, ctx) -> {
                LOGGER.error("Panel request {} failed", ctx.path(), exception);
                ctx.status(500).json(Map.of("error", "Interner Fehler, siehe Log des Controllers"));
            });

            // ---- session
            config.routes.post("/api/login", this::login);
            config.routes.post("/api/logout", this.self(this::logout));
            config.routes.get("/api/session", this.viewer(ctx -> ctx.json(this.sessionJson(this.session(ctx)))));
            config.routes.post("/api/account/password", this.self(this::changePassword));

            // ---- reading
            config.routes.get("/api/overview", this.viewer(ctx -> ctx.json(this.overview())));
            config.routes.get("/api/players", this.viewer(ctx -> ctx.json(this.playersJson())));
            config.routes.get("/api/servers/{name}/log", this.viewer(ctx -> ctx.json(this.server(ctx).recentLines())));
            config.routes.get("/api/tasks/{name}", this.viewer(ctx -> ctx.json(this.taskJson(this.task(ctx)))));

            // ---- changing (admin)
            config.routes.post("/api/servers/start", this.admin(this::startServers));
            config.routes.post("/api/servers/{name}/stop", this.admin(ctx -> this.result(ctx, this.cloud.servers().stop(this.server(ctx).name()), "wird gestoppt")));
            config.routes.post("/api/servers/{name}/restart", this.admin(ctx -> this.result(ctx, this.cloud.servers().restart(this.server(ctx).name()), "wird neu gestartet")));
            config.routes.post("/api/servers/{name}/kill", this.admin(ctx -> this.result(ctx, this.cloud.servers().kill(this.server(ctx).name()), "wurde beendet")));
            config.routes.post("/api/servers/{name}/command", this.admin(this::serverCommand));
            config.routes.post("/api/tasks", this.admin(this::createTask));
            config.routes.post("/api/tasks/{name}", this.admin(this::changeTask));
            config.routes.delete("/api/tasks/{name}", this.admin(this::deleteTask));
            config.routes.post("/api/players/{uuid}/send", this.admin(this::sendPlayer));
            config.routes.post("/api/players/{uuid}/kick", this.admin(this::kickPlayer));
            config.routes.post("/api/maintenance", this.admin(this::maintenance));
            config.routes.post("/api/alert", this.admin(this::alert));
            config.routes.post("/api/command", this.admin(this::command));
            config.routes.get("/api/users", this.adminRead(ctx -> ctx.json(this.users.all().stream()
                    .map(user -> Map.of("name", user.name(), "role", user.role().id(), "totp", user.hasTotp())).toList())));
            config.routes.post("/api/users", this.admin(this::createUser));
            config.routes.delete("/api/users/{name}", this.admin(this::deleteUser));

            // ---- live data
            config.routes.wsBeforeUpgrade("/api/live", ctx -> {
                if (this.sessions.get(ctx.cookie(COOKIE)) == null) {
                    throw new UnauthorizedResponse("Nicht angemeldet");
                }
                // browsers always send Origin for WebSockets; another site must not use the cookie
                String origin = ctx.header("Origin");
                if (origin == null || !this.isSameOrigin(origin, ctx.header("Host"))) {
                    throw new ForbiddenResponse("Fremde Herkunft");
                }
            });
            config.routes.ws("/api/live", ws -> {
                ws.onConnect(ctx -> {
                    LiveClient client = new LiveClient(ctx, ctx.cookie(COOKIE));
                    this.live.put(ctx.sessionId(), client);
                    client.send(this.overviewMessage());
                });
                ws.onMessage(ctx -> {
                    LiveClient client = this.live.get(ctx.sessionId());
                    if (client != null) {
                        this.liveMessage(client, ctx.message());
                    }
                });
                ws.onClose(ctx -> {
                    LiveClient client = this.live.remove(ctx.sessionId());
                    if (client != null) {
                        client.unsubscribe();
                    }
                });
            });
        }).start(host, port);
        this.ticker.scheduleWithFixedDelay(this::pushOverview, 2, 2, TimeUnit.SECONDS);
        this.ticker.scheduleWithFixedDelay(this.sessions::cleanUp, 1, 1, TimeUnit.MINUTES);
        LOGGER.info("Web panel on http://{}:{}", host, port);
        if (this.users.isEmpty()) {
            LOGGER.warn("The web panel has no accounts yet - create one with 'user create <name> admin'");
        }
    }

    public void stop() {
        this.ticker.shutdownNow();
        if (this.app != null) {
            this.app.stop();
        }
    }

    public SessionStore sessions() {
        return this.sessions;
    }

    // ---------------------------------------------------------------- access

    private Handler viewer(Handler handler) {
        return ctx -> {
            ctx.attribute(SESSION_ATTRIBUTE, this.requireSession(ctx));
            handler.handle(ctx);
        };
    }

    /** any role, but a changing request: CSRF token needed */
    private Handler self(Handler handler) {
        return ctx -> {
            SessionStore.Session session = this.requireSession(ctx);
            this.checkCsrf(ctx, session);
            ctx.attribute(SESSION_ATTRIBUTE, session);
            handler.handle(ctx);
        };
    }

    private Handler admin(Handler handler) {
        return ctx -> {
            SessionStore.Session session = this.requireSession(ctx);
            if (session.role() != Role.ADMIN) {
                throw new ForbiddenResponse("Nur für Admins");
            }
            this.checkCsrf(ctx, session);
            ctx.attribute(SESSION_ATTRIBUTE, session);
            handler.handle(ctx);
        };
    }

    private Handler adminRead(Handler handler) {
        return ctx -> {
            SessionStore.Session session = this.requireSession(ctx);
            if (session.role() != Role.ADMIN) {
                throw new ForbiddenResponse("Nur für Admins");
            }
            ctx.attribute(SESSION_ATTRIBUTE, session);
            handler.handle(ctx);
        };
    }

    private SessionStore.Session requireSession(Context ctx) {
        SessionStore.Session session = this.sessions.get(ctx.cookie(COOKIE));
        if (session == null || this.users.get(session.user()) == null) {
            throw new UnauthorizedResponse("Nicht angemeldet");
        }
        return session;
    }

    private SessionStore.Session session(Context ctx) {
        return ctx.attribute(SESSION_ATTRIBUTE);
    }

    private void checkCsrf(Context ctx, SessionStore.Session session) {
        String token = ctx.header("X-CSRF-Token");
        if (token == null || !MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), session.csrf().getBytes(StandardCharsets.UTF_8))) {
            throw new ForbiddenResponse("CSRF-Token fehlt oder ist falsch");
        }
        String origin = ctx.header("Origin");
        if (origin != null && !this.isSameOrigin(origin, ctx.header("Host"))) {
            throw new ForbiddenResponse("Fremde Herkunft");
        }
    }

    private boolean isSameOrigin(String origin, @Nullable String host) {
        if (host == null) {
            return false;
        }
        try {
            URI uri = URI.create(origin);
            String authority = uri.getPort() >= 0 ? uri.getHost() + ":" + uri.getPort() : uri.getHost();
            return host.equalsIgnoreCase(authority);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    // ---------------------------------------------------------------- session

    private void login(Context ctx) throws IOException {
        JsonObject body = body(ctx);
        String name = string(body, "name", 32);
        String password = string(body, "password", 256);
        String code = optional(body, "code");
        String address = clientAddress(ctx);
        if (this.sessions.isLocked(name, address)) {
            throw new HttpResponseException(429, "Zu viele Fehlversuche, versuche es später erneut");
        }
        PanelUser user = this.users.get(name);
        boolean passwordValid;
        try {
            if (!this.hashing.tryAcquire(5, TimeUnit.SECONDS)) {
                throw new HttpResponseException(503, "Gerade zu viele Anmeldungen, versuche es gleich erneut");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new HttpResponseException(503, "Abgebrochen");
        }
        try {
            passwordValid = PasswordHasher.verify(password, user != null ? user.passwordHash() : null);
        } finally {
            this.hashing.release();
        }
        if (!passwordValid || user == null) {
            this.sessions.failed(name, address);
            LOGGER.warn("Failed panel login for {} from {}", name, address);
            throw new UnauthorizedResponse("Name oder Passwort falsch");
        }
        if (user.hasTotp()) {
            if (code == null || code.isBlank()) {
                ctx.status(401).json(Map.of("error", "Code aus der Authenticator-App erforderlich", "needsCode", true));
                return;
            }
            long step = Totp.verify(user.totpSecret(), code.strip(), user.lastTotpStep());
            if (step < 0) {
                this.sessions.failed(name, address);
                LOGGER.warn("Wrong panel 2FA code for {} from {}", name, address);
                ctx.status(401).json(Map.of("error", "Code falsch", "needsCode", true));
                return;
            }
            this.users.update(user.withLastTotpStep(step));
        }
        this.sessions.succeeded(name);
        String token = this.sessions.create(user);
        ctx.res().addHeader("Set-Cookie", this.cookie(ctx, token, COOKIE_MAX_AGE));
        LOGGER.info("{} logged into the panel from {}", user.name(), address);
        ctx.json(this.sessionJson(this.sessions.get(token)));
    }

    private void logout(Context ctx) {
        this.sessions.remove(ctx.cookie(COOKIE));
        ctx.res().addHeader("Set-Cookie", this.cookie(ctx, "", 0));
        ctx.json(Map.of("ok", true));
    }

    private String cookie(Context ctx, String value, int maxAge) {
        // Secure only over HTTPS (reverse proxy); plain HTTP reaches the panel only on this machine or through SSH
        boolean https = "https".equalsIgnoreCase(ctx.scheme()) || "https".equalsIgnoreCase(ctx.header("X-Forwarded-Proto"));
        return COOKIE + "=" + value + "; Path=/; Max-Age=" + maxAge + "; HttpOnly; SameSite=Strict" + (https ? "; Secure" : "");
    }

    private Map<String, Object> sessionJson(SessionStore.Session session) {
        return Map.of("name", session.user(), "role", session.role().id(), "csrf", session.csrf());
    }

    private void changePassword(Context ctx) throws IOException {
        SessionStore.Session session = this.session(ctx);
        JsonObject body = body(ctx);
        PanelUser user = this.users.get(session.user());
        if (user == null || !PasswordHasher.verify(string(body, "current", 256), user.passwordHash())) {
            throw new ForbiddenResponse("Aktuelles Passwort falsch");
        }
        String password = string(body, "password", 256);
        UserStore.checkPassword(password);
        this.users.update(user.withPassword(PasswordHasher.hash(password)));
        this.sessions.removeUser(user.name());
        ctx.res().addHeader("Set-Cookie", this.cookie(ctx, "", 0));
        ctx.json(Map.of("ok", true, "message", "Passwort geändert, bitte neu anmelden"));
    }

    // ---------------------------------------------------------------- reading

    private Map<String, Object> overview() {
        Runtime runtime = Runtime.getRuntime();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("players", this.cloud.hub().players().size());
        result.put("maintenance", this.cloud.network().maintenance());
        result.put("memoryUsed", (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024));
        result.put("memoryMax", runtime.maxMemory() / (1024 * 1024));
        List<Map<String, Object>> servers = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (CloudServer server : this.cloud.servers().servers()) {
            ServerState state = server.state();
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("name", server.name());
            entry.put("task", server.task().name());
            entry.put("software", server.task().software().id());
            entry.put("lifecycle", server.lifecycle().name());
            entry.put("port", server.port());
            entry.put("players", server.onlineCount());
            entry.put("maxPlayers", state != null ? state.maxPlayers() : 0);
            entry.put("motd", state != null ? state.motd() : "");
            entry.put("joinable", state != null && state.joinable());
            entry.put("uptime", server.startedAt() > 0 ? (now - server.startedAt()) / 1000 : 0);
            servers.add(entry);
        }
        result.put("servers", servers);
        result.put("tasks", this.cloud.tasks().tasks().stream().map(this::taskJson).toList());
        return result;
    }

    private Map<String, Object> taskJson(Task task) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("name", task.name());
        entry.put("software", task.software().id());
        entry.put("memory", task.memory());
        entry.put("jvmFlags", String.join(" ", task.jvmFlags()));
        entry.put("templates", task.templates());
        entry.put("groups", task.groups());
        entry.put("minServices", task.minServices());
        entry.put("maxServices", task.maxServices());
        entry.put("static", task.staticServer());
        entry.put("lobby", task.lobby());
        entry.put("maintenance", task.maintenance());
        entry.put("port", task.port());
        entry.put("properties", task.properties());
        entry.put("running", this.cloud.servers().serversOf(task.name()).size());
        return entry;
    }

    private List<Map<String, Object>> playersJson() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (PlayerSnapshot player : this.cloud.hub().players().all()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("uuid", player.uniqueId().toString());
            entry.put("name", player.name());
            entry.put("server", player.server() != null ? player.server() : "");
            entry.put("proxy", player.proxy());
            entry.put("joinedAt", player.joinedAt());
            result.add(entry);
        }
        return result;
    }

    // ---------------------------------------------------------------- changing

    private void startServers(Context ctx) {
        JsonObject body = body(ctx);
        Task task = this.cloud.tasks().task(string(body, "task", 32));
        if (task == null) {
            throw new NotFoundResponse("Unbekannter Task");
        }
        int count = body.has("count") ? body.get("count").getAsInt() : 1;
        if (count < 1 || count > 50) {
            throw new BadRequestResponse("Anzahl zwischen 1 und 50");
        }
        Map<String, Object> properties = new LinkedHashMap<>();
        if (body.has("properties") && body.get("properties").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : body.getAsJsonObject("properties").entrySet()) {
                if (entry.getValue().isJsonPrimitive()) {
                    properties.put(entry.getKey(), Task.parseProperty(entry.getValue().getAsString()));
                }
            }
        }
        List<String> started = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            started.add(this.cloud.servers().start(task, properties).name());
        }
        this.audit(ctx, "started " + started);
        ctx.json(Map.of("ok", true, "message", String.join(", ", started) + " startet"));
    }

    private void serverCommand(Context ctx) {
        CloudServer server = this.server(ctx);
        String line = string(body(ctx), "line", 1000);
        if (!server.sendCommand(line)) {
            throw new IllegalStateException(server.name() + " läuft nicht");
        }
        this.audit(ctx, "sent '" + line + "' to " + server.name());
        ctx.json(Map.of("ok", true));
    }

    private void createTask(Context ctx) throws IOException {
        JsonObject body = body(ctx);
        String name = string(body, "name", 32);
        Software software = Software.byId(string(body, "software", 16));
        if (!de.fel1x.teamcrimx.cloud.task.Names.isValid(name) || software == null) {
            throw new BadRequestResponse("Ungültiger Name oder unbekannte Software");
        }
        if (this.cloud.tasks().task(name) != null) {
            throw new IllegalStateException("Task " + name + " gibt es schon");
        }
        int memory = body.has("memory") ? Math.max(256, body.get("memory").getAsInt()) : (software.isProxy() ? 512 : 2048);
        Task task = Task.create(name, software, memory);
        this.cloud.tasks().save(task);
        for (String template : task.templates()) {
            this.cloud.servers().createTemplate(template);
        }
        this.audit(ctx, "created task " + name);
        ctx.json(Map.of("ok", true, "message", "Task " + name + " angelegt"));
    }

    private void changeTask(Context ctx) throws IOException {
        Task task = this.task(ctx);
        JsonObject body = body(ctx);
        String key = string(body, "key", 64);
        String value = optional(body, "value");
        Task changed = task.with(key, value != null ? value : "");
        this.cloud.tasks().save(changed);
        this.audit(ctx, "set " + key + " of " + task.name() + " to '" + value + "'");
        ctx.json(Map.of("ok", true, "message", key + " gespeichert"));
    }

    private void deleteTask(Context ctx) throws IOException {
        Task task = this.task(ctx);
        if (!this.cloud.servers().serversOf(task.name()).isEmpty()) {
            throw new IllegalStateException("Von " + task.name() + " laufen noch Server");
        }
        this.cloud.tasks().delete(task.name());
        this.audit(ctx, "deleted task " + task.name());
        ctx.json(Map.of("ok", true, "message", "Task " + task.name() + " gelöscht"));
    }

    private void sendPlayer(Context ctx) {
        PlayerSnapshot player = this.player(ctx);
        String target = optional(body(ctx), "server");
        if (target != null && !target.isBlank()) {
            CloudServer server = this.cloud.servers().server(target);
            if (server == null || server.task().isProxy()) {
                throw new NotFoundResponse("Unbekannter Server");
            }
            target = server.name();
        } else {
            target = null;
        }
        this.cloud.hub().connect(player.uniqueId(), target);
        this.audit(ctx, "sent " + player.name() + " to " + (target != null ? target : "a lobby"));
        ctx.json(Map.of("ok", true, "message", player.name() + " wird gesendet"));
    }

    private void kickPlayer(Context ctx) {
        PlayerSnapshot player = this.player(ctx);
        String reason = optional(body(ctx), "reason");
        String text = "Du wurdest vom Netzwerk geworfen" + (reason != null && !reason.isBlank() ? "\nGrund: " + reason : "");
        this.cloud.hub().kick(player.uniqueId(), ChatJson.plain(text, "red"));
        this.audit(ctx, "kicked " + player.name());
        ctx.json(Map.of("ok", true, "message", player.name() + " wurde gekickt"));
    }

    private void maintenance(Context ctx) throws IOException {
        JsonObject body = body(ctx);
        if (!body.has("enabled")) {
            throw new BadRequestResponse("enabled fehlt");
        }
        boolean enabled = body.get("enabled").getAsBoolean();
        this.cloud.network().setMaintenance(enabled);
        this.cloud.hub().pushMaintenance();
        this.audit(ctx, "maintenance " + enabled);
        ctx.json(Map.of("ok", true, "message", "Wartung " + (enabled ? "an" : "aus")));
    }

    private void alert(Context ctx) {
        String message = string(body(ctx), "message", 256);
        this.cloud.hub().broadcastChat(ChatJson.network(message));
        this.audit(ctx, "alert '" + message + "'");
        ctx.json(Map.of("ok", true, "message", "Gesendet"));
    }

    private void command(Context ctx) {
        String line = string(body(ctx), "line", 1000);
        SessionStore.Session session = this.session(ctx);
        List<String> output = new ArrayList<>();
        CommandSource source = new CommandSource() {
            @Override
            public String name() {
                return session.user() + " (Panel)";
            }

            @Override
            public void send(String message) {
                synchronized (output) {
                    output.add(message);
                }
            }
        };
        this.audit(ctx, "runs '" + line + "'");
        this.cloud.commands().dispatch(source, line);
        synchronized (output) {
            ctx.json(Map.of("ok", true, "output", List.copyOf(output)));
        }
    }

    private void createUser(Context ctx) throws IOException {
        JsonObject body = body(ctx);
        Role role = Role.byId(string(body, "role", 16));
        if (role == null) {
            throw new BadRequestResponse("Rolle admin oder viewer");
        }
        PanelUser user = this.users.create(string(body, "name", 32), string(body, "password", 256), role);
        this.audit(ctx, "created account " + user.name() + " (" + role.id() + ")");
        ctx.json(Map.of("ok", true, "message", "Konto " + user.name() + " angelegt"));
    }

    private void deleteUser(Context ctx) throws IOException {
        String name = ctx.pathParam("name");
        if (name.equalsIgnoreCase(this.session(ctx).user())) {
            throw new BadRequestResponse("Das eigene Konto löschst du in der Konsole");
        }
        if (!this.users.delete(name)) {
            throw new NotFoundResponse("Unbekanntes Konto");
        }
        this.sessions.removeUser(name);
        this.audit(ctx, "deleted account " + name);
        ctx.json(Map.of("ok", true, "message", "Konto " + name + " gelöscht"));
    }

    // ---------------------------------------------------------------- live data

    private final class LiveClient {
        private final WsContext context;
        private final @Nullable String token;
        private @Nullable CloudServer subscribed;
        private final Consumer<String> screen = line -> this.send(logMessage(line));

        private LiveClient(WsContext context, @Nullable String token) {
            this.context = context;
            this.token = token;
        }

        private synchronized void send(String text) {
            try {
                this.context.send(text);
            } catch (RuntimeException exception) {
                LOGGER.debug("Could not send live data", exception);
            }
        }

        private synchronized void subscribe(@Nullable CloudServer server) {
            this.unsubscribe();
            if (server != null) {
                this.subscribed = server;
                server.recentLines().forEach(line -> this.send(logMessage(line)));
                server.addScreen(this.screen);
            }
        }

        private synchronized void unsubscribe() {
            if (this.subscribed != null) {
                this.subscribed.removeScreen(this.screen);
                this.subscribed = null;
            }
        }
    }

    private void liveMessage(LiveClient client, String text) {
        try {
            JsonObject message = JsonParser.parseString(text).getAsJsonObject();
            JsonElement log = message.get("log");
            client.subscribe(log != null && !log.isJsonNull() ? this.cloud.servers().server(log.getAsString()) : null);
        } catch (RuntimeException exception) {
            LOGGER.debug("Invalid live message", exception);
        }
    }

    private void pushOverview() {
        if (this.live.isEmpty()) {
            return;
        }
        try {
            String message = this.overviewMessage();
            for (Map.Entry<String, LiveClient> entry : this.live.entrySet()) {
                LiveClient client = entry.getValue();
                if (this.sessions.get(client.token) == null) {
                    // logged out or expired
                    client.unsubscribe();
                    client.context.closeSession(4401, "Sitzung abgelaufen");
                    this.live.remove(entry.getKey());
                    continue;
                }
                client.send(message);
            }
        } catch (RuntimeException exception) {
            LOGGER.warn("Pushing live data failed", exception);
        }
    }

    private String overviewMessage() {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("type", "overview");
        message.put("data", this.overview());
        return GSON.toJson(message);
    }

    private static String logMessage(String line) {
        JsonObject message = new JsonObject();
        message.addProperty("type", "log");
        message.addProperty("line", line);
        return message.toString();
    }

    // ---------------------------------------------------------------- helper

    private void result(Context ctx, boolean success, String what) {
        if (!success) {
            throw new NotFoundResponse("Unbekannter Server");
        }
        this.audit(ctx, what + ": " + ctx.pathParam("name"));
        ctx.json(Map.of("ok", true, "message", ctx.pathParam("name") + " " + what));
    }

    private void audit(Context ctx, String action) {
        LOGGER.info("[Panel] {} {}", this.session(ctx).user(), action);
    }

    private CloudServer server(Context ctx) {
        CloudServer server = this.cloud.servers().server(ctx.pathParam("name"));
        if (server == null) {
            throw new NotFoundResponse("Unbekannter Server");
        }
        return server;
    }

    private Task task(Context ctx) {
        Task task = this.cloud.tasks().task(ctx.pathParam("name"));
        if (task == null) {
            throw new NotFoundResponse("Unbekannter Task");
        }
        return task;
    }

    private PlayerSnapshot player(Context ctx) {
        UUID uniqueId;
        try {
            uniqueId = UUID.fromString(ctx.pathParam("uuid"));
        } catch (IllegalArgumentException exception) {
            throw new BadRequestResponse("Ungültige UUID");
        }
        PlayerSnapshot player = this.cloud.hub().players().get(uniqueId);
        if (player == null) {
            throw new NotFoundResponse("Spieler ist nicht online");
        }
        return player;
    }

    // behind the reverse proxy every request comes from 127.0.0.1; the proxy appends the real address
    private static String clientAddress(Context ctx) {
        String forwarded = ctx.header("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] hops = forwarded.split(",");
            return hops[hops.length - 1].strip();
        }
        return ctx.ip();
    }

    private static JsonObject body(Context ctx) {
        try {
            JsonElement element = JsonParser.parseString(ctx.body());
            if (!element.isJsonObject()) {
                throw new BadRequestResponse("JSON-Objekt erwartet");
            }
            return element.getAsJsonObject();
        } catch (JsonParseException exception) {
            throw new BadRequestResponse("Ungültiges JSON");
        }
    }

    private static String string(JsonObject body, String key, int maxLength) {
        String value = optional(body, key);
        if (value == null || value.isBlank()) {
            throw new BadRequestResponse(key + " fehlt");
        }
        if (value.length() > maxLength) {
            throw new BadRequestResponse(key + " ist zu lang");
        }
        return value;
    }

    private static @Nullable String optional(JsonObject body, String key) {
        JsonElement element = body.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : null;
    }
}
