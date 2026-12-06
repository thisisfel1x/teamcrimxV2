package de.fel1x.teamcrimx.crimxapi.network;

import eu.cloudnetservice.driver.channel.ChannelMessage;
import eu.cloudnetservice.driver.document.Document;
import eu.cloudnetservice.driver.event.EventListener;
import eu.cloudnetservice.driver.event.EventManager;
import eu.cloudnetservice.driver.event.events.channel.ChannelMessageReceiveEvent;
import eu.cloudnetservice.driver.inject.InjectionLayer;
import eu.cloudnetservice.driver.provider.CloudServiceProvider;
import eu.cloudnetservice.driver.provider.ServiceTaskProvider;
import eu.cloudnetservice.driver.registry.ServiceRegistry;
import eu.cloudnetservice.driver.service.ServiceConfiguration;
import eu.cloudnetservice.driver.service.ServiceCreateResult;
import eu.cloudnetservice.driver.service.ServiceInfoSnapshot;
import eu.cloudnetservice.driver.service.ServiceLifeCycle;
import eu.cloudnetservice.driver.service.ServiceTask;
import eu.cloudnetservice.modules.bridge.BridgeDocProperties;
import eu.cloudnetservice.modules.bridge.BridgeServiceHelper;
import eu.cloudnetservice.modules.bridge.event.BridgeProxyPlayerDisconnectEvent;
import eu.cloudnetservice.modules.bridge.event.BridgeProxyPlayerLoginEvent;
import eu.cloudnetservice.modules.bridge.event.BridgeProxyPlayerServerSwitchEvent;
import eu.cloudnetservice.modules.bridge.player.CloudOfflinePlayer;
import eu.cloudnetservice.modules.bridge.player.CloudPlayer;
import eu.cloudnetservice.modules.bridge.player.PlayerManager;
import eu.cloudnetservice.wrapper.configuration.WrapperConfiguration;
import eu.cloudnetservice.wrapper.event.ServiceInfoPropertiesConfigureEvent;
import eu.cloudnetservice.wrapper.holder.ServiceInfoHolder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * {@link NetworkBridge} backed by CloudNet v4 (driver + bridge module).
 * <p>
 * This is the only class of the whole project which talks to CloudNet. CloudNet v4 hands out its
 * services through dependency injection; they are looked up once in the constructor.
 */
public class CloudNetBridge implements NetworkBridge {

    private final PlayerManager playerManager;
    private final CloudServiceProvider serviceProvider;
    private final ServiceTaskProvider taskProvider;
    private final EventManager eventManager;
    private final WrapperConfiguration wrapperConfiguration;
    private final ServiceInfoHolder serviceInfoHolder;
    private final BridgeServiceHelper serviceHelper;

    /** CloudNet channel of all server messages; the message key is the channel of the caller */
    private static final String MESSAGE_CHANNEL = "crimx";

    private final List<NetworkListener> listeners = new CopyOnWriteArrayList<>();
    private final Map<String, List<Consumer<Map<String, String>>>> messageListeners = new ConcurrentHashMap<>();
    /** custom properties of this server, added to every service info update */
    private final Map<String, Object> publishedProperties = new ConcurrentHashMap<>();
    private volatile boolean joinable;

    public CloudNetBridge() {
        InjectionLayer<?> layer = InjectionLayer.ext();
        this.playerManager = ServiceRegistry.registry().defaultInstance(PlayerManager.class);
        this.serviceProvider = layer.instance(CloudServiceProvider.class);
        this.taskProvider = layer.instance(ServiceTaskProvider.class);
        this.eventManager = layer.instance(EventManager.class);
        this.wrapperConfiguration = layer.instance(WrapperConfiguration.class);
        this.serviceInfoHolder = layer.instance(ServiceInfoHolder.class);
        this.serviceHelper = layer.instance(BridgeServiceHelper.class);

        this.eventManager.registerListener(this);
    }

    /**
     * Stops listening to CloudNet events.
     */
    public void close() {
        this.eventManager.unregisterListener(this);
        this.listeners.clear();
    }

    // ---------------------------------------------------------------- players

    @Override
    public boolean isOnline(UUID uniqueId) {
        return this.playerManager.onlinePlayer(uniqueId) != null;
    }

    @Override
    public @Nullable String getName(UUID uniqueId) {
        CloudPlayer onlinePlayer = this.playerManager.onlinePlayer(uniqueId);
        if (onlinePlayer != null) {
            return onlinePlayer.name();
        }
        CloudOfflinePlayer offlinePlayer = this.playerManager.offlinePlayer(uniqueId);
        return offlinePlayer != null ? offlinePlayer.name() : null;
    }

    @Override
    public @Nullable UUID getUniqueId(String name) {
        CloudPlayer onlinePlayer = this.playerManager.firstOnlinePlayer(name);
        if (onlinePlayer != null) {
            return onlinePlayer.uniqueId();
        }
        CloudOfflinePlayer offlinePlayer = this.playerManager.firstOfflinePlayer(name);
        return offlinePlayer != null ? offlinePlayer.uniqueId() : null;
    }

    @Override
    public @Nullable String getServerName(UUID uniqueId) {
        CloudPlayer player = this.playerManager.onlinePlayer(uniqueId);
        return player != null && player.connectedService() != null ? player.connectedService().serverName() : null;
    }

    @Override
    public @Nullable String getTaskName(UUID uniqueId) {
        CloudPlayer player = this.playerManager.onlinePlayer(uniqueId);
        return player != null && player.connectedService() != null ? player.connectedService().taskName() : null;
    }

    @Override
    public void sendMessage(UUID uniqueId, Component message) {
        if (this.isOnline(uniqueId)) {
            this.playerManager.playerExecutor(uniqueId).sendChatMessage(message);
        }
    }

    @Override
    public void broadcastMessage(Component message) {
        this.playerManager.globalPlayerExecutor().sendChatMessage(message);
    }

    @Override
    public void connect(UUID uniqueId, String serverName) {
        this.playerManager.playerExecutor(uniqueId).connect(serverName);
    }

    @Override
    public void connectToFallback(UUID uniqueId) {
        this.playerManager.playerExecutor(uniqueId).connectToFallback();
    }

    @Override
    public Component getDisplayName(UUID uniqueId) {
        String name = this.getName(uniqueId);
        return Component.text(name != null ? name : "Unbekannt", NamedTextColor.YELLOW);
    }

    // ---------------------------------------------------------------- servers

    @Override
    public String getCurrentServerName() {
        return this.wrapperConfiguration.serviceConfiguration().serviceId().name();
    }

    @Override
    public String getCurrentTaskName() {
        return this.wrapperConfiguration.serviceConfiguration().serviceId().taskName();
    }

    @Override
    public List<ServerInfo> getServers() {
        List<ServerInfo> servers = new ArrayList<>();
        for (ServiceInfoSnapshot service : this.serviceProvider.services()) {
            servers.add(toServerInfo(service));
        }
        return servers;
    }

    @Override
    public @Nullable String startServer(String taskName, Map<String, Object> properties) {
        ServiceTask task = this.taskProvider.serviceTask(taskName);
        if (task == null) {
            return null;
        }

        ServiceCreateResult result = ServiceConfiguration.builder(task)
                .properties(toDocument(properties))
                .build().createNewService();
        if (result.state() != ServiceCreateResult.State.CREATED) {
            return null;
        }
        result.serviceInfo().provider().start();
        return result.serviceInfo().name();
    }

    @Override
    public void startPreparedServer(String serverName) {
        this.serviceProvider.serviceProviderByName(serverName).start();
    }

    @Override
    public Map<String, Object> getStartProperties() {
        return toMap(this.wrapperConfiguration.serviceConfiguration().propertyHolder());
    }

    @Override
    public boolean isJoinable() {
        return this.joinable;
    }

    @Override
    public void publishServerState(String motd, int maxPlayers, boolean joinable, Map<String, Object> properties) {
        this.joinable = joinable;
        this.serviceHelper.motd().set(motd);
        this.serviceHelper.maxPlayers().set(maxPlayers);
        // the bridge treats a server as "in game" if state or extra contain "ingame"
        this.serviceHelper.state().set(joinable ? "LOBBY" : "INGAME");
        this.serviceHelper.extra().set(joinable ? "lobby" : "ingame");

        this.publishedProperties.clear();
        this.publishedProperties.putAll(properties);
        this.serviceInfoHolder.publishServiceInfoUpdate();
    }

    @Override
    public void sendServerMessage(String serverName, String channel, Map<String, String> payload) {
        String json = new org.bson.Document(new HashMap<>(payload)).toJson();
        ChannelMessage.builder()
                .channel(MESSAGE_CHANNEL)
                .message(channel)
                .targetService(serverName)
                .build(buffer -> buffer.writeString(json))
                .send();
    }

    @Override
    public void addServerMessageListener(String channel, Consumer<Map<String, String>> listener) {
        this.messageListeners.computeIfAbsent(channel, key -> new CopyOnWriteArrayList<>()).add(listener);
    }

    @Override
    public void addListener(NetworkListener listener) {
        this.listeners.add(listener);
    }

    @Override
    public void removeListener(NetworkListener listener) {
        this.listeners.remove(listener);
    }

    // ---------------------------------------------------------------- CloudNet events

    // CloudNet rebuilds the service info on every update - custom properties have to be added each time
    @EventListener
    public void handle(ServiceInfoPropertiesConfigureEvent event) {
        this.publishedProperties.forEach((key, value) -> event.propertyHolder().append(key, value));
    }

    @EventListener
    public void handle(ChannelMessageReceiveEvent event) {
        if (!MESSAGE_CHANNEL.equals(event.channel())) {
            return;
        }
        List<Consumer<Map<String, String>>> receivers = this.messageListeners.get(event.message());
        if (receivers == null || receivers.isEmpty()) {
            return;
        }
        Map<String, String> payload = new HashMap<>();
        try {
            org.bson.Document.parse(event.content().readString()).forEach((key, value) -> payload.put(key, String.valueOf(value)));
        } catch (RuntimeException exception) {
            Logger.getLogger("CrimxAPI").log(Level.WARNING, "Invalid server message on " + event.message(), exception);
            return;
        }
        Map<String, String> view = Map.copyOf(payload);
        receivers.forEach(receiver -> receiver.accept(view));
    }

    @EventListener
    public void handle(BridgeProxyPlayerLoginEvent event) {
        UUID uniqueId = event.cloudPlayer().uniqueId();
        this.listeners.forEach(listener -> listener.onNetworkJoin(uniqueId));
    }

    @EventListener
    public void handle(BridgeProxyPlayerDisconnectEvent event) {
        UUID uniqueId = event.cloudPlayer().uniqueId();
        this.listeners.forEach(listener -> listener.onNetworkQuit(uniqueId));
    }

    @EventListener
    public void handle(BridgeProxyPlayerServerSwitchEvent event) {
        UUID uniqueId = event.cloudPlayer().uniqueId();
        String server = event.target().serverName();
        String task = event.target().taskName();
        this.listeners.forEach(listener -> listener.onServerSwitch(uniqueId, server, task));
    }

    // ---------------------------------------------------------------- conversion

    private static ServerInfo toServerInfo(ServiceInfoSnapshot service) {
        boolean online = service.connected() && service.readPropertyOrDefault(BridgeDocProperties.IS_ONLINE, false);
        ServiceLifeCycle lifeCycle = service.lifeCycle();

        // requested properties first, published ones win
        Map<String, Object> properties = new HashMap<>(toMap(service.configuration().propertyHolder()));
        properties.putAll(toMap(service.propertyHolder()));

        return new ServerInfo(
                service.name(),
                service.serviceId().taskName(),
                service.serviceId().taskServiceId(),
                Set.copyOf(service.configuration().groups()),
                online,
                lifeCycle == ServiceLifeCycle.RUNNING && !online,
                lifeCycle == ServiceLifeCycle.PREPARED,
                BridgeServiceHelper.inGameService(service),
                service.readPropertyOrDefault(BridgeDocProperties.ONLINE_COUNT, 0),
                service.readPropertyOrDefault(BridgeDocProperties.MAX_PLAYERS, 0),
                Objects.requireNonNullElse(service.readProperty(BridgeDocProperties.MOTD), ""),
                Map.copyOf(properties));
    }

    // only simple values are of interest - nested documents (player lists, plugins) are skipped
    private static Map<String, Object> toMap(@Nullable Document document) {
        Map<String, Object> map = new HashMap<>();
        if (document == null) {
            return map;
        }
        for (String key : document.keys()) {
            try {
                Object value = document.readObject(key, Object.class, null);
                if (value instanceof String || value instanceof Number || value instanceof Boolean) {
                    map.put(key, value);
                }
            } catch (RuntimeException ignored) {
                // not a simple value
            }
        }
        return map;
    }

    private static Document toDocument(Map<String, Object> properties) {
        Document.Mutable document = Document.newJsonDocument();
        properties.forEach(document::append);
        return document;
    }
}
