package de.fel1x.teamcrimx.cloud.server;

/** Told about every change of a server, e.g. by the hub to update the plugins */
public interface ServerListener {

    void changed(CloudServer server);

    void removed(CloudServer server);
}
