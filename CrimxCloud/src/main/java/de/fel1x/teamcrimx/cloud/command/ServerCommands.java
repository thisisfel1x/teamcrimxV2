package de.fel1x.teamcrimx.cloud.command;

import de.fel1x.teamcrimx.cloud.CrimxCloud;
import de.fel1x.teamcrimx.cloud.console.Console;
import de.fel1x.teamcrimx.cloud.protocol.ServerState;
import de.fel1x.teamcrimx.cloud.server.CloudServer;
import de.fel1x.teamcrimx.cloud.task.Task;

import java.io.IOException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static de.fel1x.teamcrimx.cloud.protocol.CommandText.hl;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.field;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.entry;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.join;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.muted;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.error;

/**
 * Commands for single servers: {@code start}, {@code stop}, {@code restart}, {@code kill},
 * {@code list}, {@code info}, {@code screen}, {@code cmd}, {@code copy}.
 */
public final class ServerCommands {

    private ServerCommands() {
    }

    public static void registerAll(CrimxCloud cloud, CommandManager commands) {
        commands.register(new Start(cloud));
        commands.register(new Stop(cloud));
        commands.register(new Restart(cloud));
        commands.register(new Kill(cloud));
        commands.register(new ListServers(cloud));
        commands.register(new Info(cloud));
        commands.register(new Screen(cloud));
        commands.register(new Cmd(cloud));
        commands.register(new Copy(cloud));
    }

    private static CloudServer server(CrimxCloud cloud, List<String> args, Command command) throws CommandException {
        if (args.isEmpty()) {
            throw command.usageError();
        }
        CloudServer server = cloud.servers().server(args.getFirst());
        if (server == null) {
            throw new CommandException("Unbekannter Server: " + args.getFirst());
        }
        return server;
    }

    private static String duration(long millis) {
        Duration duration = Duration.ofMillis(Math.max(0, millis));
        return duration.toHours() > 0
                ? String.format("%d h %d min", duration.toHours(), duration.toMinutesPart())
                : String.format("%d min %d s", duration.toMinutes(), duration.toSecondsPart());
    }

    // ---------------------------------------------------------------- start

    private record Start(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "start";
        }

        @Override
        public String description() {
            return "Startet Server eines Tasks";
        }

        @Override
        public List<String> usage() {
            return List.of("<task> [anzahl] [property=wert ...]");
        }

        @Override
        public void execute(CommandSource source, List<String> args) throws CommandException {
            if (args.isEmpty()) {
                throw this.usageError();
            }
            Task task = this.cloud.tasks().task(args.getFirst());
            if (task == null) {
                throw new CommandException("Unbekannter Task: " + args.getFirst());
            }
            int count = 1;
            Map<String, Object> properties = new LinkedHashMap<>();
            for (String arg : args.subList(1, args.size())) {
                int separator = arg.indexOf('=');
                if (separator > 0) {
                    properties.put(arg.substring(0, separator), Task.parseProperty(arg.substring(separator + 1)));
                } else {
                    try {
                        count = Integer.parseInt(arg);
                    } catch (NumberFormatException exception) {
                        throw new CommandException("Keine Anzahl und keine Property: " + arg);
                    }
                }
            }
            if (count < 1 || count > 50) {
                throw new CommandException("Anzahl zwischen 1 und 50");
            }
            for (int i = 0; i < count; i++) {
                try {
                    CloudServer server = this.cloud.servers().start(task, properties);
                    source.send(hl(server.name()) + " startet " + muted("(Port " + server.port() + ")"));
                } catch (IllegalStateException exception) {
                    throw new CommandException(exception.getMessage());
                }
            }
        }

        @Override
        public List<String> complete(List<String> args) {
            return args.size() == 1 ? Completions.tasks(this.cloud) : List.of();
        }
    }

    // ---------------------------------------------------------------- stop, restart, kill

    private record Stop(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "stop";
        }

        @Override
        public String description() {
            return "Stoppt einen Server oder alle eines Tasks";
        }

        @Override
        public List<String> usage() {
            return List.of("<server>", "task:<task>");
        }

        @Override
        public void execute(CommandSource source, List<String> args) throws CommandException {
            if (args.isEmpty()) {
                throw this.usageError();
            }
            String target = args.getFirst();
            if (target.toLowerCase().startsWith("task:")) {
                String taskName = target.substring("task:".length());
                List<CloudServer> servers = this.cloud.servers().serversOf(taskName);
                if (servers.isEmpty()) {
                    throw new CommandException("Von " + taskName + " läuft kein Server");
                }
                servers.forEach(server -> this.cloud.servers().stop(server.name()));
                source.send(hl(servers.size()) + " Server von " + hl(taskName) + " werden gestoppt"
                        + (this.minServices(taskName) > 0 ? " " + muted("(min-services startet neue, setze es vorher auf 0)") : ""));
                return;
            }
            CloudServer server = server(this.cloud, args, this);
            this.cloud.servers().stop(server.name());
            source.send(hl(server.name()) + " wird gestoppt");
        }

        private int minServices(String taskName) {
            Task task = this.cloud.tasks().task(taskName);
            return task != null ? task.minServices() : 0;
        }

        @Override
        public List<String> complete(List<String> args) {
            if (args.size() != 1) {
                return List.of();
            }
            List<String> candidates = new java.util.ArrayList<>(Completions.servers(this.cloud));
            Completions.tasks(this.cloud).forEach(task -> candidates.add("task:" + task));
            return candidates;
        }
    }

    private record Restart(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "restart";
        }

        @Override
        public String description() {
            return "Stoppt einen Server und startet einen neuen desselben Tasks";
        }

        @Override
        public List<String> usage() {
            return List.of("<server>");
        }

        @Override
        public void execute(CommandSource source, List<String> args) throws CommandException {
            CloudServer server = server(this.cloud, args, this);
            this.cloud.servers().restart(server.name());
            source.send(hl(server.name()) + " wird neu gestartet");
        }

        @Override
        public List<String> complete(List<String> args) {
            return args.size() == 1 ? Completions.servers(this.cloud) : List.of();
        }
    }

    private record Kill(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "kill";
        }

        @Override
        public String description() {
            return "Beendet einen Server sofort, ohne zu speichern";
        }

        @Override
        public List<String> usage() {
            return List.of("<server>");
        }

        @Override
        public void execute(CommandSource source, List<String> args) throws CommandException {
            CloudServer server = server(this.cloud, args, this);
            this.cloud.servers().kill(server.name());
            source.send(hl(server.name()) + " wurde beendet");
        }

        @Override
        public List<String> complete(List<String> args) {
            return args.size() == 1 ? Completions.servers(this.cloud) : List.of();
        }
    }

    // ---------------------------------------------------------------- list, info

    private record ListServers(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "list";
        }

        @Override
        public List<String> aliases() {
            return List.of("ls", "servers");
        }

        @Override
        public String description() {
            return "Zeigt alle Server";
        }

        @Override
        public List<String> usage() {
            return List.of("[task]");
        }

        @Override
        public boolean modifies() {
            return false;
        }

        @Override
        public void execute(CommandSource source, List<String> args) {
            List<CloudServer> servers = args.isEmpty() ? this.cloud.servers().servers()
                    : this.cloud.servers().serversOf(args.getFirst());
            if (servers.isEmpty()) {
                source.send("Keine Server");
                return;
            }
            source.send("Server " + muted("(" + servers.size() + ")"));
            for (CloudServer server : servers) {
                ServerState state = server.state();
                String players = server.onlineCount() + "/" + (state != null ? state.maxPlayers() : "?");
                String motd = state != null && !state.motd().isBlank() ? " " + muted(state.motd()) : "";
                source.send(entry(join(hl(server.name()), server.lifecycle().name(), players + " Spieler",
                        "Port " + server.port()) + motd));
            }
        }

        @Override
        public List<String> complete(List<String> args) {
            return args.size() == 1 ? Completions.tasks(this.cloud) : List.of();
        }
    }

    private record Info(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "info";
        }

        @Override
        public String description() {
            return "Zeigt Details eines Servers";
        }

        @Override
        public List<String> usage() {
            return List.of("<server>");
        }

        @Override
        public boolean modifies() {
            return false;
        }

        @Override
        public void execute(CommandSource source, List<String> args) throws CommandException {
            CloudServer server = server(this.cloud, args, this);
            ServerState state = server.state();
            Process process = server.process();
            source.send(field("Server", server.name()));
            source.send(field("Task", server.task().name() + " (" + server.task().software().id() + ", "
                    + server.task().memory() + " MB)"));
            source.send(field("Zustand", server.lifecycle() + (state != null && !state.joinable() ? ", nicht joinbar" : "")));
            source.send(field("Port", server.port()));
            source.send(field("Ordner", this.cloud.directory().relativize(server.directory())));
            if (process != null) {
                source.send(field("Prozess", "PID " + process.pid() + (process.isAlive() ? ", läuft seit "
                        + duration(System.currentTimeMillis() - server.startedAt()) : ", beendet")));
                process.info().totalCpuDuration().ifPresent(cpu -> source.send(field("CPU-Zeit", duration(cpu.toMillis()))));
            }
            source.send(field("Spieler", server.onlineCount() + (state != null ? "/" + state.maxPlayers() : "")));
            if (state != null) {
                source.send(field("MOTD", state.motd().isBlank() ? "-" : state.motd()));
                source.send(field("Properties", state.properties().isEmpty() ? "-" : state.properties()));
            }
            source.send(field("Start-Properties", server.startProperties().isEmpty() ? "-" : server.startProperties()));
            source.send(field("Gruppen", server.groups().isEmpty() ? "-" : String.join(", ", server.groups())));
        }

        @Override
        public List<String> complete(List<String> args) {
            return args.size() == 1 ? Completions.servers(this.cloud) : List.of();
        }
    }

    // ---------------------------------------------------------------- console

    private record Screen(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "screen";
        }

        @Override
        public String description() {
            return "Zeigt die Konsole eines Servers live, Eingaben gehen an ihn";
        }

        @Override
        public List<String> usage() {
            return List.of("<server>");
        }

        @Override
        public void execute(CommandSource source, List<String> args) throws CommandException {
            CloudServer server = server(this.cloud, args, this);
            if (!(source instanceof Console console)) {
                // proxy and panel show the log differently
                server.recentLines().stream().skip(Math.max(0, server.recentLines().size() - 30)).forEach(source::send);
                return;
            }
            console.enterScreen(server);
        }

        @Override
        public List<String> complete(List<String> args) {
            return args.size() == 1 ? Completions.servers(this.cloud) : List.of();
        }
    }

    private record Cmd(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "cmd";
        }

        @Override
        public List<String> aliases() {
            return List.of("execute");
        }

        @Override
        public String description() {
            return "Sendet einen Befehl an die Konsole eines Servers";
        }

        @Override
        public List<String> usage() {
            return List.of("<server> <befehl ...>");
        }

        @Override
        public void execute(CommandSource source, List<String> args) throws CommandException {
            if (args.size() < 2) {
                throw this.usageError();
            }
            CloudServer server = server(this.cloud, args, this);
            String line = String.join(" ", args.subList(1, args.size()));
            if (!server.sendCommand(line)) {
                throw new CommandException(server.name() + " läuft nicht");
            }
            source.send("An " + hl(server.name()) + " gesendet " + muted("●") + " " + line);
        }

        @Override
        public List<String> complete(List<String> args) {
            return args.size() == 1 ? Completions.servers(this.cloud) : List.of();
        }
    }

    private record Copy(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "copy";
        }

        @Override
        public String description() {
            return "Kopiert den Ordner eines Servers ins Template (ohne Logs und Caches)";
        }

        @Override
        public List<String> usage() {
            return List.of("<server> [template]");
        }

        @Override
        public void execute(CommandSource source, List<String> args) throws CommandException {
            CloudServer server = server(this.cloud, args, this);
            String template = args.size() > 1 ? args.get(1) : null;
            source.send("Kopiere " + hl(server.name()) + " ...");
            // the server saves its worlds first, the console stays usable meanwhile
            Thread.ofVirtual().name("copy-" + server.name()).start(() -> {
                try {
                    String target = this.cloud.servers().copyToTemplate(server.name(), template);
                    source.send(hl(server.name()) + " liegt jetzt in " + hl("templates/" + target));
                } catch (IOException exception) {
                    source.send(error("Kopieren fehlgeschlagen: " + exception.getMessage()));
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        @Override
        public List<String> complete(List<String> args) {
            return switch (args.size()) {
                case 1 -> Completions.servers(this.cloud);
                case 2 -> Completions.templates(this.cloud);
                default -> List.of();
            };
        }
    }
}
