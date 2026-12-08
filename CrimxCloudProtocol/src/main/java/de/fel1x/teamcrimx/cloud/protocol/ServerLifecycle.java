package de.fel1x.teamcrimx.cloud.protocol;

public enum ServerLifecycle {
    /** created (folder ready) but not started */
    PREPARED,
    /** process runs, the plugin has not connected to the hub yet */
    STARTING,
    /** connected to the hub */
    ONLINE,
    /** asked to stop */
    STOPPING
}
