package de.fel1x.teamcrimx.cloud.command;

import de.fel1x.teamcrimx.cloud.CrimxCloud;
import de.fel1x.teamcrimx.cloud.task.Names;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

/** {@code template list|create} - folders under {@code templates/} */
public final class TemplateCommand implements Command {

    private final CrimxCloud cloud;

    public TemplateCommand(CrimxCloud cloud) {
        this.cloud = cloud;
    }

    @Override
    public String name() {
        return "template";
    }

    @Override
    public List<String> aliases() {
        return List.of("templates");
    }

    @Override
    public String description() {
        return "Templates anzeigen und anlegen";
    }

    @Override
    public List<String> usage() {
        return List.of("list", "create <präfix>/<name>");
    }

    // read-only subcommands are allowed for viewers, the others check it themselves
    @Override
    public boolean modifies() {
        return false;
    }

    @Override
    public void execute(CommandSource source, List<String> args) throws CommandException {
        String sub = args.isEmpty() ? "list" : args.getFirst().toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list" -> {
                List<String> templates = Completions.templates(this.cloud);
                source.send(templates.isEmpty() ? "Keine Templates" : "Templates: " + String.join(", ", templates));
            }
            case "create" -> {
                if (!source.canModify()) {
                    throw new CommandException("Dafür fehlt dir die Berechtigung");
                }
                if (args.size() < 2 || !Names.isValidTemplate(args.get(1))) {
                    throw new CommandException("Templates heißen <präfix>/<name>, z. B. lobby/default");
                }
                try {
                    this.cloud.servers().createTemplate(args.get(1));
                } catch (IOException exception) {
                    throw new CommandException("Anlegen fehlgeschlagen: " + exception.getMessage());
                }
                source.send("Template " + args.get(1) + " liegt unter templates/" + args.get(1));
            }
            default -> throw this.usageError();
        }
    }

    @Override
    public List<String> complete(List<String> args) {
        return args.size() == 1 ? List.of("list", "create") : List.of();
    }
}
