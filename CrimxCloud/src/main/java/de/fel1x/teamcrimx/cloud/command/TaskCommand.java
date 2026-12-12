package de.fel1x.teamcrimx.cloud.command;

import de.fel1x.teamcrimx.cloud.CrimxCloud;
import de.fel1x.teamcrimx.cloud.task.Names;
import de.fel1x.teamcrimx.cloud.task.Software;
import de.fel1x.teamcrimx.cloud.task.Task;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.Locale;

import static de.fel1x.teamcrimx.cloud.protocol.CommandText.hl;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.field;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.entry;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.join;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.muted;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.error;

/** {@code task list|info|create|delete|set|template|group} */
public final class TaskCommand implements Command {

    private static final List<String> KEYS = List.of("software", "memory", "jvm-flags", "min-services", "max-services",
            "static", "lobby", "maintenance", "port", "properties.");

    private final CrimxCloud cloud;

    public TaskCommand(CrimxCloud cloud) {
        this.cloud = cloud;
    }

    @Override
    public String name() {
        return "task";
    }

    @Override
    public List<String> aliases() {
        return List.of("tasks");
    }

    @Override
    public String description() {
        return "Tasks anlegen, ändern und anzeigen";
    }

    @Override
    public List<String> usage() {
        return List.of("list", "info <task>", "create <name> <paper|asp|velocity> [speicher-mb]", "delete <task>",
                "set <task> <einstellung> [wert]", "template <add|remove> <task> <template>",
                "group <add|remove> <task> <gruppe>");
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
        if (!source.canModify() && !sub.equals("list") && !sub.equals("info")) {
            throw new CommandException("Dafür fehlt dir die Berechtigung");
        }
        try {
            switch (sub) {
                case "list" -> this.list(source);
                case "info" -> this.info(source, this.task(args, 1));
                case "create" -> this.create(source, args);
                case "delete" -> this.delete(source, this.task(args, 1));
                case "set" -> this.set(source, args);
                case "template" -> this.template(source, args);
                case "group" -> this.group(source, args);
                default -> throw this.usageError();
            }
        } catch (IOException exception) {
            throw new CommandException("Speichern fehlgeschlagen: " + exception.getMessage());
        }
    }

    private void list(CommandSource source) {
        List<Task> tasks = this.cloud.tasks().tasks();
        if (tasks.isEmpty()) {
            source.send("Keine Tasks - leg einen mit 'task create' an");
            return;
        }
        source.send("Tasks " + muted("(" + tasks.size() + ")"));
        for (Task task : tasks) {
            int running = this.cloud.servers().serversOf(task.name()).size();
            String flags = (task.lobby() ? ", Lobby" : "") + (task.maintenance() ? ", Wartung" : "");
            source.send(entry(join(hl(task.name()), task.software().id() + ", " + task.memory() + " MB",
                    running + " laufend " + muted("(min " + task.minServices() + ", max "
                            + (task.maxServices() < 0 ? "-" : task.maxServices()) + flags + ")"))));
        }
    }

    private void info(CommandSource source, Task task) {
        source.send(field("Task", task.name()));
        source.send(field("software", task.software().id()));
        source.send(field("memory", task.memory() + " MB"));
        source.send(field("jvm-flags", task.jvmFlags().isEmpty() ? "-" : String.join(" ", task.jvmFlags())));
        source.send(field("groups", task.groups().isEmpty() ? "-" : String.join(", ", task.groups())));
        source.send(field("templates", String.join(", ", this.cloud.tasks().templatesOf(task))));
        source.send(field("min-services", task.minServices()));
        source.send(field("max-services", task.maxServices() < 0 ? "unbegrenzt" : task.maxServices()));
        source.send(field("static", task.staticServer()));
        source.send(field("lobby", task.lobby()));
        source.send(field("maintenance", task.maintenance()));
        source.send(field("port", task.port() > 0 ? task.port() : "automatisch"));
        source.send(field("properties", task.properties().isEmpty() ? "-" : task.properties()));
    }

    private void create(CommandSource source, List<String> args) throws CommandException, IOException {
        if (args.size() < 3) {
            throw this.usageError();
        }
        String name = args.get(1);
        if (!Names.isValid(name)) {
            throw new CommandException("Ungültiger Name: nur Buchstaben, Ziffern, _ und -, höchstens 32 Zeichen");
        }
        if (this.cloud.tasks().task(name) != null) {
            throw new CommandException("Task " + name + " gibt es schon");
        }
        Software software = Software.byId(args.get(2));
        if (software == null) {
            throw new CommandException("Unbekannte Software: " + args.get(2) + " (paper, asp, velocity)");
        }
        int memory = software.isProxy() ? 512 : 2048;
        if (args.size() > 3) {
            memory = parseMemory(args.get(3));
        }
        Task task = Task.create(name, software, memory);
        this.cloud.tasks().save(task);
        for (String template : task.templates()) {
            this.cloud.servers().createTemplate(template);
        }
        source.send("Task " + hl(name) + " angelegt " + muted("●") + " Templates " + hl(String.join(", ", task.templates())));
    }

    private void delete(CommandSource source, Task task) throws CommandException, IOException {
        if (!this.cloud.servers().serversOf(task.name()).isEmpty()) {
            throw new CommandException("Von " + task.name() + " laufen noch Server, stoppe sie zuerst");
        }
        this.cloud.tasks().delete(task.name());
        source.send("Task " + hl(task.name()) + " gelöscht " + muted("(Templates bleiben)"));
    }

    private void set(CommandSource source, List<String> args) throws CommandException, IOException {
        if (args.size() < 3) {
            throw this.usageError();
        }
        Task task = this.task(args, 1);
        String key = args.get(2).toLowerCase(Locale.ROOT);
        String value = String.join(" ", args.subList(3, args.size()));
        if (value.isEmpty() && !key.startsWith("properties.")) {
            throw new CommandException("Es fehlt ein Wert");
        }
        Task changed;
        try {
            changed = task.with(key, value);
        } catch (IllegalArgumentException exception) {
            throw new CommandException(exception.getMessage());
        }
        this.cloud.tasks().save(changed);
        // min/max are kept by the next tick and maintenance is pushed to the proxies at once
        boolean immediate = Set.of("min-services", "max-services", "maintenance").contains(key);
        source.send(hl(key) + " von " + hl(task.name()) + (value.isEmpty() ? " entfernt" : " ist jetzt " + hl(value))
                + " " + muted(immediate ? "(gilt sofort)" : "(gilt für neu gestartete Server)"));
    }

    private void template(CommandSource source, List<String> args) throws CommandException, IOException {
        if (args.size() < 4) {
            throw this.usageError();
        }
        Task task = this.task(args, 2);
        String template = args.get(3);
        if (!Names.isValidTemplate(template)) {
            throw new CommandException("Templates heißen <präfix>/<name>, z. B. bedwars/default");
        }
        List<String> templates = new ArrayList<>(task.templates());
        switch (args.get(1).toLowerCase(Locale.ROOT)) {
            case "add" -> {
                if (templates.contains(template)) {
                    throw new CommandException(task.name() + " nutzt " + template + " schon");
                }
                templates.add(template);
                this.cloud.servers().createTemplate(template);
            }
            case "remove" -> {
                if (!templates.remove(template)) {
                    throw new CommandException(task.name() + " nutzt " + template + " nicht");
                }
            }
            default -> throw this.usageError();
        }
        this.cloud.tasks().save(task.withTemplates(templates));
        source.send(field("Templates von " + task.name(), templates.isEmpty() ? "-" : String.join(", ", templates)));
    }

    private void group(CommandSource source, List<String> args) throws CommandException, IOException {
        if (args.size() < 4) {
            throw this.usageError();
        }
        Task task = this.task(args, 2);
        String group = args.get(3);
        List<String> groups = new ArrayList<>(task.groups());
        switch (args.get(1).toLowerCase(Locale.ROOT)) {
            case "add" -> {
                if (this.cloud.tasks().group(group) == null) {
                    throw new CommandException("Gruppe " + group + " gibt es nicht ('group create')");
                }
                if (groups.stream().anyMatch(group::equalsIgnoreCase)) {
                    throw new CommandException(task.name() + " ist schon in " + group);
                }
                groups.add(this.cloud.tasks().group(group).name());
            }
            case "remove" -> {
                if (!groups.removeIf(group::equalsIgnoreCase)) {
                    throw new CommandException(task.name() + " ist nicht in " + group);
                }
            }
            default -> throw this.usageError();
        }
        this.cloud.tasks().save(task.withGroups(groups));
        source.send(field("Gruppen von " + task.name(), groups.isEmpty() ? "-" : String.join(", ", groups)));
    }

    // ---------------------------------------------------------------- helper

    private Task task(List<String> args, int index) throws CommandException {
        if (args.size() <= index) {
            throw this.usageError();
        }
        Task task = this.cloud.tasks().task(args.get(index));
        if (task == null) {
            throw new CommandException("Unbekannter Task: " + args.get(index));
        }
        return task;
    }

    static int parseMemory(String value) throws CommandException {
        try {
            int memory = Integer.parseInt(value);
            if (memory < 256) {
                throw new CommandException("Mindestens 256 MB");
            }
            return memory;
        } catch (NumberFormatException exception) {
            throw new CommandException("Keine Zahl: " + value);
        }
    }

    @Override
    public List<String> complete(List<String> args) {
        if (args.size() == 1) {
            return List.of("list", "info", "create", "delete", "set", "template", "group");
        }
        String sub = args.getFirst().toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "info", "delete" -> args.size() == 2 ? Completions.tasks(this.cloud) : List.of();
            case "create" -> args.size() == 3 ? Arrays.stream(Software.values()).map(Software::id).toList() : List.of();
            case "set" -> switch (args.size()) {
                case 2 -> Completions.tasks(this.cloud);
                case 3 -> KEYS;
                case 4 -> switch (args.get(2).toLowerCase(Locale.ROOT)) {
                    case "software" -> Arrays.stream(Software.values()).map(Software::id).toList();
                    case "static", "lobby", "maintenance" -> List.of("true", "false");
                    default -> List.of();
                };
                default -> List.of();
            };
            case "template", "group" -> switch (args.size()) {
                case 2 -> List.of("add", "remove");
                case 3 -> Completions.tasks(this.cloud);
                case 4 -> sub.equals("template") ? Completions.templates(this.cloud) : Completions.groups(this.cloud);
                default -> List.of();
            };
            default -> List.of();
        };
    }
}
