package de.fel1x.teamcrimx.cloud.command;

import java.util.List;

public final class HelpCommand implements Command {

    private final CommandManager commands;

    public HelpCommand(CommandManager commands) {
        this.commands = commands;
    }

    @Override
    public String name() {
        return "help";
    }

    @Override
    public List<String> aliases() {
        return List.of("?");
    }

    @Override
    public String description() {
        return "Zeigt alle Befehle";
    }

    @Override
    public List<String> usage() {
        return List.of("[befehl]");
    }

    @Override
    public boolean modifies() {
        return false;
    }

    @Override
    public void execute(CommandSource source, List<String> args) throws CommandException {
        if (!args.isEmpty()) {
            Command command = this.commands.command(args.getFirst());
            if (command == null) {
                throw new CommandException("Unbekannter Befehl: " + args.getFirst());
            }
            source.send(command.name() + " - " + command.description());
            command.usage().forEach(line -> source.send("  " + command.name() + " " + line));
            return;
        }
        source.send("Befehle (Details mit 'help <befehl>'):");
        for (Command command : this.commands.commands()) {
            source.send(String.format("  %-10s %s", command.name(), command.description()));
        }
    }

    @Override
    public List<String> complete(List<String> args) {
        return args.size() == 1 ? this.commands.commands().stream().map(Command::name).toList() : List.of();
    }
}
