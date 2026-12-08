package de.fel1x.teamcrimx.cloud.command;

/** Who runs a command: the console, later an admin on the proxy or in the web panel */
public interface CommandSource {

    String name();

    /** Sends one line of output */
    void send(String message);

    /** @return {@code false} for read-only sources (viewer role of the panel) */
    default boolean canModify() {
        return true;
    }
}
