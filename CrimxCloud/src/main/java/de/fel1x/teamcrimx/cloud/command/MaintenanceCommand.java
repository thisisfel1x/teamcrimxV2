package de.fel1x.teamcrimx.cloud.command;

import de.fel1x.teamcrimx.cloud.CrimxCloud;
import de.fel1x.teamcrimx.cloud.task.Task;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

import static de.fel1x.teamcrimx.cloud.protocol.CommandText.hl;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.field;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.entry;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.join;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.muted;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.error;

/** {@code maintenance [an|aus]}, {@code maintenance task <task> <an|aus>} */
public final class MaintenanceCommand implements Command {

    private final CrimxCloud cloud;

    public MaintenanceCommand(CrimxCloud cloud) {
        this.cloud = cloud;
    }

    @Override
    public String name() {
        return "maintenance";
    }

    @Override
    public List<String> aliases() {
        return List.of("wartung");
    }

    @Override
    public String description() {
        return "Wartungsmodus des Netzwerks oder eines Tasks";
    }

    @Override
    public List<String> usage() {
        return List.of("[an|aus]", "task <task> <an|aus>");
    }

    // without arguments it only shows the state
    @Override
    public boolean modifies() {
        return false;
    }

    @Override
    public void execute(CommandSource source, List<String> args) throws CommandException {
        if (args.isEmpty()) {
            List<String> tasks = this.cloud.tasks().tasks().stream().filter(Task::maintenance).map(Task::name).toList();
            source.send(field("Wartung des Netzwerks", this.cloud.network().maintenance() ? "an" : "aus"));
            source.send(field("Tasks in Wartung", tasks.isEmpty() ? "-" : String.join(", ", tasks)));
            return;
        }
        if (!source.canModify()) {
            throw new CommandException("Dafür fehlt dir die Berechtigung");
        }
        try {
            if (args.getFirst().equalsIgnoreCase("task")) {
                if (args.size() < 3) {
                    throw this.usageError();
                }
                Task task = this.cloud.tasks().task(args.get(1));
                if (task == null) {
                    throw new CommandException("Unbekannter Task: " + args.get(1));
                }
                boolean on = this.parse(args.get(2));
                this.cloud.tasks().save(task.withMaintenance(on));
                source.send("Wartung von " + hl(task.name()) + " ist " + hl(on ? "an" : "aus"));
                return;
            }
            boolean on = this.parse(args.getFirst());
            this.cloud.network().setMaintenance(on);
            this.cloud.hub().pushMaintenance();
            source.send("Wartung des Netzwerks ist " + hl(on ? "an" : "aus") + (on ? " " + muted("(Spieler ohne Bypass werden gekickt)") : ""));
        } catch (IOException exception) {
            throw new CommandException("Speichern fehlgeschlagen: " + exception.getMessage());
        }
    }

    private boolean parse(String value) throws CommandException {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "an", "on", "true" -> true;
            case "aus", "off", "false" -> false;
            default -> throw this.usageError();
        };
    }

    @Override
    public List<String> complete(List<String> args) {
        if (args.size() == 1) {
            return List.of("an", "aus", "task");
        }
        if (args.getFirst().equalsIgnoreCase("task")) {
            return switch (args.size()) {
                case 2 -> Completions.tasks(this.cloud);
                case 3 -> List.of("an", "aus");
                default -> List.of();
            };
        }
        return List.of();
    }
}
