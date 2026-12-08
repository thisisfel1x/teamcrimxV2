package de.fel1x.teamcrimx.cloud.proxy.command;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import de.fel1x.teamcrimx.cloud.proxy.CrimxProxy;
import de.fel1x.teamcrimx.cloud.proxy.Texts;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * A short form of one cloud command with its own permission, e.g. {@code /find x} runs
 * {@code player x} on the controller.
 */
public final class ForwardCommand implements SimpleCommand {

    private final CrimxProxy plugin;
    private final String cloudCommand;
    private final String permission;

    public ForwardCommand(CrimxProxy plugin, String cloudCommand, String permission) {
        this.plugin = plugin;
        this.cloudCommand = cloudCommand;
        this.permission = permission;
    }

    @Override
    public void execute(Invocation invocation) {
        if (!(invocation.source() instanceof Player player)) {
            invocation.source().sendMessage(Texts.error("Nutze die Konsole von CrimxCloud"));
            return;
        }
        String line = (this.cloudCommand + " " + String.join(" ", invocation.arguments())).strip();
        if (!this.plugin.runCommand(player, line)) {
            player.sendMessage(Texts.error("CrimxCloud ist gerade nicht erreichbar"));
        }
    }

    @Override
    public CompletableFuture<List<String>> suggestAsync(Invocation invocation) {
        return this.plugin.complete(this.cloudCommand + " " + String.join(" ", invocation.arguments()));
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission(this.permission);
    }
}
