package de.fel1x.teamcrimx.forceitembattle.command;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;

/**
 * Registers a {@link TabExecutor} as Paper command. ForceItemBattle is a Paper plugin (it needs a bootstrapper)
 * and Paper plugins cannot declare commands in their plugin.yml - the executors stay the same as in every other
 * game of the network.
 */
public final class ExecutorCommand implements BasicCommand {

    private final String label;
    private final TabExecutor executor;
    private final @Nullable String permission;
    private final Command command;

    public ExecutorCommand(String label, TabExecutor executor, @Nullable String permission) {
        this.label = label;
        this.executor = executor;
        this.permission = permission;
        // only handed to the executor, which never executes it
        this.command = new Command(label) {
            @Override
            public boolean execute(@NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String[] args) {
                return false;
            }
        };
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        this.executor.onCommand(source.getSender(), this.command, this.label, args);
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        // Paper passes no argument while nothing was typed after the command - the executors expect one empty one
        String[] completed = args.length == 0 ? new String[]{""} : args;
        List<String> suggestions = this.executor.onTabComplete(source.getSender(), this.command, this.label, completed);
        return suggestions != null ? suggestions : List.of();
    }

    @Override
    public @Nullable String permission() {
        return this.permission;
    }
}
