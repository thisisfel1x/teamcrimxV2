package de.fel1x.teamcrimx.cloud.proxy.command;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import de.fel1x.teamcrimx.cloud.proxy.CrimxProxy;
import de.fel1x.teamcrimx.cloud.proxy.Texts;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** {@code /cloud <befehl>} - the commands of the controller console, run by a player */
public final class CloudCommand implements SimpleCommand {

    private static final String PERMISSION = "crimxcloud.command";

    private final CrimxProxy plugin;

    public CloudCommand(CrimxProxy plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(Invocation invocation) {
        if (!(invocation.source() instanceof Player player)) {
            invocation.source().sendMessage(Texts.error("Nutze die Konsole von CrimxCloud"));
            return;
        }
        String line = String.join(" ", invocation.arguments()).strip();
        if (line.isEmpty()) {
            line = "help";
        }
        if (!this.plugin.runCommand(player, line)) {
            player.sendMessage(Texts.error("CrimxCloud ist gerade nicht erreichbar"));
        }
    }

    @Override
    public CompletableFuture<List<String>> suggestAsync(Invocation invocation) {
        String[] arguments = invocation.arguments();
        return this.plugin.complete(arguments.length == 0 ? "" : String.join(" ", arguments));
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission(PERMISSION);
    }
}
