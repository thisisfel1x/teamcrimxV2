package de.fel1x.teamcrimx.cloud.command;

import de.fel1x.teamcrimx.cloud.CrimxCloud;

import java.util.List;

/** Stops all servers (games, then lobbies, then proxies) and the controller */
public final class ShutdownCommand implements Command {

    private final CrimxCloud cloud;

    public ShutdownCommand(CrimxCloud cloud) {
        this.cloud = cloud;
    }

    @Override
    public String name() {
        return "shutdown";
    }

    @Override
    public List<String> aliases() {
        return List.of("end", "exit");
    }

    @Override
    public String description() {
        return "Fährt alle Server und die Cloud herunter";
    }

    @Override
    public List<String> usage() {
        return List.of("");
    }

    @Override
    public void execute(CommandSource source, List<String> args) {
        source.send("Die Cloud fährt herunter...");
        Thread.ofPlatform().name("shutdown-command").start(this.cloud::shutdown);
    }
}
