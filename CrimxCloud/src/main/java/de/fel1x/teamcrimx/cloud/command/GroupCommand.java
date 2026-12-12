package de.fel1x.teamcrimx.cloud.command;

import de.fel1x.teamcrimx.cloud.CrimxCloud;
import de.fel1x.teamcrimx.cloud.task.Group;
import de.fel1x.teamcrimx.cloud.task.Names;
import de.fel1x.teamcrimx.cloud.task.Task;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static de.fel1x.teamcrimx.cloud.protocol.CommandText.hl;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.field;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.entry;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.join;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.muted;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.error;

/** {@code group list|create|delete|template} - shared templates of several tasks */
public final class GroupCommand implements Command {

    private final CrimxCloud cloud;

    public GroupCommand(CrimxCloud cloud) {
        this.cloud = cloud;
    }

    @Override
    public String name() {
        return "group";
    }

    @Override
    public List<String> aliases() {
        return List.of("groups");
    }

    @Override
    public String description() {
        return "Gruppen mit gemeinsamen Templates";
    }

    @Override
    public List<String> usage() {
        return List.of("list", "create <name>", "delete <gruppe>", "template <add|remove> <gruppe> <template>");
    }

    // read-only subcommands are allowed for viewers, the others check it themselves
    @Override
    public boolean modifies() {
        return false;
    }

    @Override
    public void execute(CommandSource source, List<String> args) throws CommandException {
        if (args.isEmpty()) {
            throw this.usageError();
        }
        String sub = args.getFirst().toLowerCase(Locale.ROOT);
        if (!source.canModify() && !sub.equals("list")) {
            throw new CommandException("Dafür fehlt dir die Berechtigung");
        }
        try {
            switch (sub) {
                case "list" -> {
                    List<Group> groups = this.cloud.tasks().groups();
                    if (groups.isEmpty()) {
                        source.send("Keine Gruppen");
                        return;
                    }
                    for (Group group : groups) {
                        List<String> members = this.cloud.tasks().tasks().stream()
                                .filter(task -> task.groups().stream().anyMatch(group.name()::equalsIgnoreCase))
                                .map(Task::name).toList();
                        source.send(entry(join(hl(group.name()),
                                "Templates " + hl(group.templates().isEmpty() ? "-" : String.join(", ", group.templates())),
                                "Tasks " + hl(members.isEmpty() ? "-" : String.join(", ", members)))));
                    }
                }
                case "create" -> {
                    if (args.size() < 2) {
                        throw this.usageError();
                    }
                    String name = args.get(1);
                    if (!Names.isValid(name)) {
                        throw new CommandException("Ungültiger Name: nur Buchstaben, Ziffern, _ und -, höchstens 32 Zeichen");
                    }
                    if (this.cloud.tasks().group(name) != null) {
                        throw new CommandException("Gruppe " + name + " gibt es schon");
                    }
                    this.cloud.tasks().save(new Group(name, List.of()));
                    source.send("Gruppe " + hl(name) + " angelegt");
                }
                case "delete" -> {
                    Group group = this.group(args, 1);
                    boolean used = this.cloud.tasks().tasks().stream()
                            .anyMatch(task -> task.groups().stream().anyMatch(group.name()::equalsIgnoreCase));
                    if (used) {
                        throw new CommandException("Gruppe " + group.name() + " wird noch von Tasks genutzt");
                    }
                    this.cloud.tasks().deleteGroup(group.name());
                    source.send("Gruppe " + hl(group.name()) + " gelöscht");
                }
                case "template" -> {
                    if (args.size() < 4) {
                        throw this.usageError();
                    }
                    Group group = this.group(args, 2);
                    String template = args.get(3);
                    if (!Names.isValidTemplate(template)) {
                        throw new CommandException("Templates heißen <präfix>/<name>, z. B. global/all");
                    }
                    List<String> templates = new ArrayList<>(group.templates());
                    switch (args.get(1).toLowerCase(Locale.ROOT)) {
                        case "add" -> {
                            if (templates.contains(template)) {
                                throw new CommandException(group.name() + " nutzt " + template + " schon");
                            }
                            templates.add(template);
                            this.cloud.servers().createTemplate(template);
                        }
                        case "remove" -> {
                            if (!templates.remove(template)) {
                                throw new CommandException(group.name() + " nutzt " + template + " nicht");
                            }
                        }
                        default -> throw this.usageError();
                    }
                    this.cloud.tasks().save(new Group(group.name(), templates));
                    source.send(field("Templates von " + group.name(), templates.isEmpty() ? "-" : String.join(", ", templates)));
                }
                default -> throw this.usageError();
            }
        } catch (IOException exception) {
            throw new CommandException("Speichern fehlgeschlagen: " + exception.getMessage());
        }
    }

    private Group group(List<String> args, int index) throws CommandException {
        if (args.size() <= index) {
            throw this.usageError();
        }
        Group group = this.cloud.tasks().group(args.get(index));
        if (group == null) {
            throw new CommandException("Unbekannte Gruppe: " + args.get(index));
        }
        return group;
    }

    @Override
    public List<String> complete(List<String> args) {
        if (args.size() == 1) {
            return List.of("list", "create", "delete", "template");
        }
        return switch (args.getFirst().toLowerCase(Locale.ROOT)) {
            case "delete" -> args.size() == 2 ? Completions.groups(this.cloud) : List.of();
            case "template" -> switch (args.size()) {
                case 2 -> List.of("add", "remove");
                case 3 -> Completions.groups(this.cloud);
                case 4 -> Completions.templates(this.cloud);
                default -> List.of();
            };
            default -> List.of();
        };
    }
}
