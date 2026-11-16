package de.fel1x.teamcrimx.crimxlobby.util;

import de.dytanic.cloudnet.driver.CloudNetDriver;
import de.dytanic.cloudnet.driver.service.ServiceInfoSnapshot;
import de.dytanic.cloudnet.ext.bridge.BridgeServiceProperty;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Snapshot of all services of the network, refreshed off the main thread every two seconds.
 * <p>
 * Asking CloudNet for services is a blocking network request. Inventories and scoreboards read
 * from this cache instead, so nothing on the main thread ever waits for the cloud.
 */
public final class ServiceCache {

    private static final long REFRESH_TICKS = 40L;

    private volatile List<ServiceInfoSnapshot> services = List.of();

    public ServiceCache(Plugin plugin) {
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::refresh, 0L, REFRESH_TICKS);
    }

    /**
     * Fetches the services right now (blocking - not for the main thread).
     */
    public List<ServiceInfoSnapshot> refresh() {
        Collection<ServiceInfoSnapshot> current = CloudNetDriver.getInstance().getCloudServiceProvider().getCloudServices();
        this.services = List.copyOf(current);
        return this.services;
    }

    public List<ServiceInfoSnapshot> getServices() {
        return this.services;
    }

    public List<ServiceInfoSnapshot> getServicesByTask(String taskName) {
        return this.services.stream()
                .filter(service -> service.getServiceId().getTaskName().equalsIgnoreCase(taskName))
                .toList();
    }

    /**
     * @return players on all online services which belong to one of the given tasks or groups
     */
    public int getOnlineCount(String... tasksOrGroups) {
        int count = 0;
        for (ServiceInfoSnapshot service : this.services) {
            if (isOnline(service) && belongsTo(service, tasksOrGroups)) {
                count += service.getProperty(BridgeServiceProperty.ONLINE_COUNT).orElse(0);
            }
        }
        return count;
    }

    public static boolean isOnline(ServiceInfoSnapshot service) {
        return service.isConnected() && service.getProperty(BridgeServiceProperty.IS_ONLINE).orElse(false);
    }

    private static boolean belongsTo(ServiceInfoSnapshot service, String... tasksOrGroups) {
        String task = service.getServiceId().getTaskName();
        List<String> groups = Arrays.asList(service.getConfiguration().getGroups());
        for (String name : tasksOrGroups) {
            if (name.equalsIgnoreCase(task) || groups.stream().anyMatch(name::equalsIgnoreCase)) {
                return true;
            }
        }
        return false;
    }
}
