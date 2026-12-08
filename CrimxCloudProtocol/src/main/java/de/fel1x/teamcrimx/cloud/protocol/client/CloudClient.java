package de.fel1x.teamcrimx.cloud.protocol.client;

import de.fel1x.teamcrimx.cloud.protocol.Packet;
import de.fel1x.teamcrimx.cloud.protocol.PacketCodec;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Connection of a server or proxy to the hub of the controller, with the WebSocket client of the
 * JDK. Reconnects on its own (1 s, doubling up to 30 s) and sends the {@link Packet.Hello} of the
 * supplier after every connect. Packets are handled on the network thread.
 */
public final class CloudClient implements WebSocket.Listener {

    private static final long MIN_BACKOFF_MILLIS = 1_000L;
    private static final long MAX_BACKOFF_MILLIS = 30_000L;

    private final URI hub;
    private final String token;
    private final Supplier<Packet.Hello> hello;
    private final Consumer<Packet> handler;
    private final Logger logger;
    private final HttpClient http;
    private final ScheduledExecutorService scheduler;
    private final StringBuilder incoming = new StringBuilder();
    private final Object sendLock = new Object();

    private volatile @Nullable WebSocket socket;
    private volatile boolean closed;
    private volatile boolean rejected;
    private long backoff = MIN_BACKOFF_MILLIS;
    private CompletableFuture<?> lastSend = CompletableFuture.completedFuture(null);

    public CloudClient(URI hub, String token, Supplier<Packet.Hello> hello, Consumer<Packet> handler, Logger logger) {
        this.hub = hub;
        this.token = token;
        this.hello = hello;
        this.handler = handler;
        this.logger = logger;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        this.scheduler = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().name("crimx-cloud-client").daemon().factory());
    }

    public void start() {
        this.scheduler.execute(this::connect);
    }

    /**
     * Closes the connection for good. Packets sent before are delivered first (at most two
     * seconds), so a last message like "stopping" still arrives.
     */
    public void close() {
        this.closed = true;
        WebSocket current = this.socket;
        if (current != null) {
            CompletableFuture<?> done;
            synchronized (this.sendLock) {
                done = this.lastSend.exceptionally(ignored -> null)
                        .thenCompose(ignored -> current.sendClose(WebSocket.NORMAL_CLOSURE, "shutdown"));
            }
            try {
                done.get(2, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException exception) {
                this.logger.log(Level.FINE, "Closing the hub connection did not finish", exception);
            }
        }
        this.scheduler.shutdownNow();
        this.http.shutdownNow();
    }

    public boolean isConnected() {
        return this.socket != null;
    }

    /**
     * Sends a packet if connected. Sends are queued, the JDK allows only one at a time.
     *
     * @return {@code false} if there is no connection
     */
    public boolean send(Packet packet) {
        WebSocket current = this.socket;
        if (current == null) {
            return false;
        }
        String text = PacketCodec.encode(packet);
        synchronized (this.sendLock) {
            this.lastSend = this.lastSend.exceptionally(ignored -> null)
                    .thenCompose(ignored -> current.sendText(text, true))
                    .whenComplete((ignored, throwable) -> {
                        if (throwable != null) {
                            this.logger.log(Level.FINE, "Could not send " + packet.getClass().getSimpleName(), throwable);
                        }
                    });
        }
        return true;
    }

    private void connect() {
        if (this.closed) {
            return;
        }
        this.http.newWebSocketBuilder()
                .header("Authorization", "Bearer " + this.token)
                .connectTimeout(Duration.ofSeconds(5))
                .buildAsync(this.hub, this)
                .whenComplete((webSocket, throwable) -> {
                    if (throwable != null) {
                        this.logger.log(Level.WARNING, "CrimxCloud hub not reachable (" + this.hub + "), retrying in "
                                + this.backoff / 1000 + " s: " + throwable.getMessage());
                        this.scheduleReconnect();
                    }
                });
    }

    private void scheduleReconnect() {
        if (this.closed || this.rejected) {
            return;
        }
        long delay = this.backoff;
        this.backoff = Math.min(MAX_BACKOFF_MILLIS, this.backoff * 2);
        this.scheduler.schedule(this::connect, delay, TimeUnit.MILLISECONDS);
    }

    // ---------------------------------------------------------------- WebSocket.Listener

    @Override
    public void onOpen(WebSocket webSocket) {
        this.backoff = MIN_BACKOFF_MILLIS;
        synchronized (this.sendLock) {
            this.lastSend = CompletableFuture.completedFuture(null);
        }
        this.socket = webSocket;
        this.logger.info("Connected to the CrimxCloud hub");
        this.send(this.hello.get());
        webSocket.request(1);
    }

    @Override
    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        this.incoming.append(data);
        if (this.incoming.length() > PacketCodec.MAX_FRAME_CHARS) {
            this.incoming.setLength(0);
            webSocket.abort();
            return null;
        }
        if (last) {
            String text = this.incoming.toString();
            this.incoming.setLength(0);
            try {
                Packet packet = PacketCodec.decode(text);
                if (packet instanceof Packet.Rejected(String reason)) {
                    this.rejected = true;
                    this.logger.severe("The CrimxCloud hub rejected this connection: " + reason);
                }
                this.handler.accept(packet);
            } catch (RuntimeException exception) {
                this.logger.log(Level.WARNING, "Invalid packet from the CrimxCloud hub", exception);
            }
        }
        webSocket.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        this.disconnected("closed (" + statusCode + (reason.isEmpty() ? "" : ", " + reason) + ")");
        return null;
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        this.disconnected("error: " + error.getMessage());
    }

    private void disconnected(String why) {
        this.socket = null;
        this.incoming.setLength(0);
        if (!this.closed) {
            this.logger.warning("Connection to the CrimxCloud hub " + why + (this.rejected ? "" : ", reconnecting"));
            this.scheduleReconnect();
        }
    }
}
