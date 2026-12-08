package de.fel1x.teamcrimx.cloud.command;

import java.util.List;

/** A command of the controller, the same for console, proxy and panel */
public interface Command {

    String name();

    default List<String> aliases() {
        return List.of();
    }

    String description();

    /** Usage lines without the command name, e.g. {@code <task> [anzahl]} */
    List<String> usage();

    /** @return {@code false} for commands that only read (allowed for viewers) */
    default boolean modifies() {
        return true;
    }

    /** @param args the words after the command name */
    void execute(CommandSource source, List<String> args) throws CommandException;

    /**
     * @param args the words after the command name, the last one is the word being typed (may be empty)
     * @return candidates for the last word
     */
    default List<String> complete(List<String> args) {
        return List.of();
    }

    default CommandException usageError() {
        return new CommandException("Nutzung: " + String.join(" | ", this.usage().stream().map(line -> this.name() + " " + line).toList()));
    }
}
