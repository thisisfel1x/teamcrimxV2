package de.fel1x.teamcrimx.cloud.command;

import de.fel1x.teamcrimx.cloud.CrimxCloud;
import de.fel1x.teamcrimx.cloud.config.CloudConfig;
import de.fel1x.teamcrimx.cloud.software.SoftwareManager;
import de.fel1x.teamcrimx.cloud.task.Software;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

import static de.fel1x.teamcrimx.cloud.protocol.CommandText.hl;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.field;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.entry;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.join;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.muted;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.error;

/** {@code software list|update|check} - server jars in {@code software/} */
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
        return List.of("list", "update <paper|velocity|asp> [version]", "check");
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
                String asp = this.cloud.software().isAspPinned() ? "software/asp.jar (fest)"
                        : config.aspVersion() + " (" + (config.aspBranch().isBlank() ? "Branch automatisch" : config.aspBranch()) + ")";
                source.send(field("Paper", config.paperVersion()));
                source.send(field("Velocity", config.velocityVersion()));
                source.send(field("AdvancedSlimePaper", asp));
                source.send(field("Neue Builds suchen", (config.updateCheckHours() > 0
                        ? "alle " + config.updateCheckHours() + " h" : "nur mit 'software update'") + ", " + config.keepBuilds() + " Builds behalten"));
                try {
                    List<String> installed = this.cloud.software().installed();
                    source.send("In software/ " + muted("(" + installed.size() + ")"));
                    installed.forEach(file -> source.send(entry(hl(file))));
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
                if (software == Software.ASP && this.cloud.software().isAspPinned()) {
                    throw new CommandException("software/asp.jar legt den Build fest - lösche die Datei, um herunterzuladen");
                }
                source.send(software == Software.ASP ? "Suche den neuesten Build..." : "Suche den neuesten stabilen Build...");
                // a download takes a while, the console stays usable
                Thread.ofVirtual().name("software-update").start(() -> this.update(source, software, version));
            }
            case "check" -> {
                if (!source.canModify()) {
                    throw new CommandException("Dafür fehlt dir die Berechtigung");
                }
                source.send("Suche neue Builds, Ergebnisse im Log...");
                Thread.ofVirtual().name("software-check").start(this.cloud::checkForUpdates);
            }
            default -> throw this.usageError();
        }
    }

    private void update(CommandSource source, Software software, String version) {
        CloudConfig old = this.cloud.config();
        CloudConfig target = version == null ? old : old.withVersion(software, version);
        try {
            this.cloud.software().setConfig(target);
            SoftwareManager.Update update = this.cloud.software().update(software);
            if (target != old) {
                this.cloud.updateConfig(target);
            }
            source.send(hl(update.file()) + (update.downloaded() ? " ist bereit " + muted("(neue Server nutzen ihn)") : " ist schon der neueste Build"));
        } catch (IOException exception) {
            this.cloud.software().setConfig(old);
            source.send(error("Update fehlgeschlagen: " + exception.getMessage()));
        } catch (InterruptedException exception) {
            this.cloud.software().setConfig(old);
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public List<String> complete(List<String> args) {
        return switch (args.size()) {
            case 1 -> List.of("list", "update", "check");
            case 2 -> args.getFirst().equalsIgnoreCase("update") ? List.of("paper", "velocity", "asp") : List.of();
            default -> List.of();
        };
    }
}
