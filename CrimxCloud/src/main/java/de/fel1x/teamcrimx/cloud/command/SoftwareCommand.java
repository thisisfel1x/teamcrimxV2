package de.fel1x.teamcrimx.cloud.command;

import de.fel1x.teamcrimx.cloud.CrimxCloud;
import de.fel1x.teamcrimx.cloud.config.CloudConfig;
import de.fel1x.teamcrimx.cloud.task.Software;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

/** {@code software list|update} - server jars in {@code software/} */
public final class SoftwareCommand implements Command {

    private final CrimxCloud cloud;

    public SoftwareCommand(CrimxCloud cloud) {
        this.cloud = cloud;
    }

    @Override
    public String name() {
        return "software";
    }

    @Override
    public String description() {
        return "Server-Jars anzeigen und aktualisieren";
    }

    @Override
    public List<String> usage() {
        return List.of("list", "update <paper|velocity> [version]");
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
                CloudConfig config = this.cloud.config();
                source.send("Paper " + config.paperVersion() + ", Velocity " + config.velocityVersion());
                try {
                    List<String> installed = this.cloud.software().installed();
                    source.send("In software/: " + (installed.isEmpty() ? "-" : String.join(", ", installed)));
                } catch (IOException exception) {
                    throw new CommandException("software/ kann nicht gelesen werden: " + exception.getMessage());
                }
            }
            case "update" -> {
                if (!source.canModify()) {
                    throw new CommandException("Dafür fehlt dir die Berechtigung");
                }
                Software software = args.size() > 1 ? Software.byId(args.get(1)) : null;
                if (software == null || !software.isDownloadable()) {
                    throw this.usageError();
                }
                String version = args.size() > 2 ? args.get(2) : null;
                source.send("Lade den neuesten stabilen Build...");
                // a download takes a while, the console stays usable
                Thread.ofVirtual().name("software-update").start(() -> this.update(source, software, version));
            }
            default -> throw this.usageError();
        }
    }

    private void update(CommandSource source, Software software, String version) {
        CloudConfig old = this.cloud.config();
        CloudConfig target = version == null ? old
                : software == Software.PAPER ? old.withPaperVersion(version) : old.withVelocityVersion(version);
        try {
            this.cloud.software().setConfig(target);
            String file = this.cloud.software().update(software);
            if (target != old) {
                this.cloud.updateConfig(target);
            }
            source.send(file + " ist bereit - neue Server nutzen ihn");
        } catch (IOException exception) {
            this.cloud.software().setConfig(old);
            source.send("Update fehlgeschlagen: " + exception.getMessage());
        } catch (InterruptedException exception) {
            this.cloud.software().setConfig(old);
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public List<String> complete(List<String> args) {
        return switch (args.size()) {
            case 1 -> List.of("list", "update");
            case 2 -> args.getFirst().equalsIgnoreCase("update") ? List.of("paper", "velocity") : List.of();
            default -> List.of();
        };
    }
}
