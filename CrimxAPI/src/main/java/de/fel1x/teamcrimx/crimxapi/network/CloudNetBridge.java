package de.fel1x.teamcrimx.crimxapi.network;

import de.dytanic.cloudnet.driver.CloudNetDriver;
import de.dytanic.cloudnet.driver.permission.IPermissionGroup;
import de.dytanic.cloudnet.driver.permission.IPermissionUser;
import de.dytanic.cloudnet.ext.bridge.AdventureComponentMessenger;
import de.dytanic.cloudnet.ext.bridge.player.ICloudOfflinePlayer;
import de.dytanic.cloudnet.ext.bridge.player.ICloudPlayer;
import de.dytanic.cloudnet.ext.bridge.player.IPlayerManager;
import de.dytanic.cloudnet.wrapper.Wrapper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * {@link NetworkBridge} backed by CloudNet v3 (driver + bridge + cloudperms module).
 */
public class CloudNetBridge implements NetworkBridge {

    private final IPlayerManager playerManager = CloudNetDriver.getInstance().getServicesRegistry()
            .getFirstService(IPlayerManager.class);

    public IPlayerManager getPlayerManager() {
        return this.playerManager;
    }

    @Override
    public boolean isOnline(UUID uniqueId) {
        return this.playerManager.getOnlinePlayer(uniqueId) != null;
    }

    @Override
    public @Nullable String getName(UUID uniqueId) {
        ICloudPlayer onlinePlayer = this.playerManager.getOnlinePlayer(uniqueId);
        if (onlinePlayer != null) {
            return onlinePlayer.getName();
        }
        ICloudOfflinePlayer offlinePlayer = this.playerManager.getOfflinePlayer(uniqueId);
        return offlinePlayer != null ? offlinePlayer.getName() : null;
    }

    @Override
    public @Nullable UUID getUniqueId(String name) {
        ICloudPlayer onlinePlayer = this.playerManager.getFirstOnlinePlayer(name);
        if (onlinePlayer != null) {
            return onlinePlayer.getUniqueId();
        }
        ICloudOfflinePlayer offlinePlayer = this.playerManager.getFirstOfflinePlayer(name);
        return offlinePlayer != null ? offlinePlayer.getUniqueId() : null;
    }

    @Override
    public @Nullable String getServerName(UUID uniqueId) {
        ICloudPlayer player = this.playerManager.getOnlinePlayer(uniqueId);
        return player != null && player.getConnectedService() != null
                ? player.getConnectedService().getServerName() : null;
    }

    @Override
    public @Nullable String getTaskName(UUID uniqueId) {
        ICloudPlayer player = this.playerManager.getOnlinePlayer(uniqueId);
        return player != null && player.getConnectedService() != null
                ? player.getConnectedService().getTaskName() : null;
    }

    @Override
    public void sendMessage(UUID uniqueId, Component message) {
        if (this.isOnline(uniqueId)) {
            AdventureComponentMessenger.sendMessage(uniqueId, message);
        }
    }

    @Override
    public void broadcastMessage(Component message) {
        AdventureComponentMessenger.broadcastMessage(message);
    }

    @Override
    public void connect(UUID uniqueId, String serverName) {
        this.playerManager.getPlayerExecutor(uniqueId).connect(serverName);
    }

    @Override
    public Component getDisplayName(UUID uniqueId) {
        String name = this.getName(uniqueId);
        if (name == null) {
            name = "Unbekannt";
        }

        TextColor color = NamedTextColor.GRAY;
        IPermissionUser permissionUser = CloudNetDriver.getInstance().getPermissionManagement().getUser(uniqueId);
        if (permissionUser != null) {
            IPermissionGroup group = CloudNetDriver.getInstance().getPermissionManagement()
                    .getHighestPermissionGroup(permissionUser);
            if (group != null) {
                color = LegacyColors.lastColor(group.getDisplay(), color);
            }
        }
        return Component.text(name, color);
    }

    @Override
    public String getCurrentServerName() {
        return Wrapper.getInstance().getServiceId().getName();
    }

    @Override
    public String getCurrentTaskName() {
        return Wrapper.getInstance().getServiceId().getTaskName();
    }
}
