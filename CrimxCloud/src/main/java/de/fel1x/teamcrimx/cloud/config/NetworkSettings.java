package de.fel1x.teamcrimx.cloud.config;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Settings of the network that change at runtime ({@code network.yml}): global maintenance.
 * Maintenance of single tasks is part of the task.
 */
public final class NetworkSettings {

    private static final String FILE = "network.yml";

    private final Path file;
    private volatile boolean maintenance;

    private NetworkSettings(Path file, boolean maintenance) {
        this.file = file;
        this.maintenance = maintenance;
    }

    public static NetworkSettings load(Path directory) throws IOException {
        Path file = directory.resolve(FILE);
        Map<String, Object> map = Yaml.read(file);
        NetworkSettings settings = new NetworkSettings(file, Yaml.bool(map, "maintenance", false));
        settings.save();
        return settings;
    }

    public boolean maintenance() {
        return this.maintenance;
    }

    public void setMaintenance(boolean maintenance) throws IOException {
        this.maintenance = maintenance;
        this.save();
    }

    private void save() throws IOException {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("maintenance", this.maintenance);
        Yaml.write(this.file, map);
    }
}
