package de.fel1x.teamcrimx.cloud.command;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static de.fel1x.teamcrimx.cloud.protocol.CommandText.error;

/** All commands; parses a line and runs the matching command */
public final class CommandManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(CommandManager.class);

    private final Map<String, Command> commands = new LinkedHashMap<>();
    private final Map<String, Command> byAlias = new LinkedHashMap<>();

    public void register(Command command) {
        this.commands.put(command.name(), command);
        this.byAlias.put(command.name(), command);
        command.aliases().forEach(alias -> this.byAlias.put(alias, command));
    }

    public Collection<Command> commands() {
        return this.commands.values();
    }

    public @Nullable Command command(String name) {
        return this.byAlias.get(name.toLowerCase(Locale.ROOT));
    }

    /** Runs a command line; problems end up as messages to the source */
    public void dispatch(CommandSource source, String line) {
        List<String> words = split(line);
        if (words.isEmpty()) {
            return;
        }
        Command command = this.command(words.getFirst());
        if (command == null) {
            source.send(error("Unbekannter Befehl, siehe 'help'"));
            return;
        }
        if (command.modifies() && !source.canModify()) {
            source.send(error("Dafür fehlt dir die Berechtigung"));
            return;
        }
        try {
            command.execute(source, words.subList(1, words.size()));
        } catch (CommandException exception) {
            source.send(error(exception.getMessage()));
        } catch (RuntimeException exception) {
            LOGGER.error("Command '{}' of {} failed", line, source.name(), exception);
            source.send(error("Fehler: " + exception.getMessage()));
        }
    }

    /**
     * @param words the words typed so far, the last one is being typed
     * @return candidates for the last word
     */
    public List<String> complete(List<String> words) {
        if (words.size() <= 1) {
            List<String> names = new ArrayList<>(this.byAlias.keySet());
            names.sort(String::compareTo);
            return names;
        }
        Command command = this.command(words.getFirst());
        return command != null ? command.complete(words.subList(1, words.size())) : List.of();
    }

    public static List<String> split(String line) {
        String trimmed = line.strip();
        return trimmed.isEmpty() ? List.of() : Arrays.asList(trimmed.split("\\s+"));
    }
}
