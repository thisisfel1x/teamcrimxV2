package de.fel1x.teamcrimx.cloud.protocol;

import java.util.Map;
import java.util.Set;

/**
 * Written by the controller into the working directory of every process it starts
 * ({@value CloudEnvironment#DESCRIPTOR_FILE}), so the plugins know who they are before the hub
 * connection exists - CrimxAPI reads the start properties while the server enables its plugins.
 */
public record ServerDescriptor(String name, String task, int taskServiceId, Set<String> groups, boolean lobby,
                               Map<String, Object> startProperties) {

    public ServerDescriptor {
        groups = Set.copyOf(groups);
        startProperties = Map.copyOf(startProperties);
    }
}
