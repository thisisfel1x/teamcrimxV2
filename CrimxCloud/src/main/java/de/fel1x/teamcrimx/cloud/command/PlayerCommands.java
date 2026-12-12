package de.fel1x.teamcrimx.cloud.command;

import de.fel1x.teamcrimx.cloud.CrimxCloud;
import de.fel1x.teamcrimx.cloud.hub.ChatJson;
import de.fel1x.teamcrimx.cloud.hub.Hub;
import de.fel1x.teamcrimx.cloud.protocol.PlayerSnapshot;
import de.fel1x.teamcrimx.cloud.server.CloudServer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static de.fel1x.teamcrimx.cloud.protocol.CommandText.hl;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.field;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.entry;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.join;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.muted;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.error;

/** {@code players}, {@code player}, {@code send}, {@code kick}, {@code alert} */
public final class PlayerCommands {

    private PlayerCommands() {
    }

    public static void registerAll(CrimxCloud cloud, CommandManager commands) {
        commands.register(new Players(cloud));
        commands.register(new PlayerInfo(cloud));
        commands.register(new Send(cloud));
        commands.register(new Kick(cloud));
        commands.register(new Alert(cloud));
    }

    private static List<String> playerNames(CrimxCloud cloud) {
        return cloud.hub().players().all().stream().map(PlayerSnapshot::name).toList();
    }

    private static PlayerSnapshot player(CrimxCloud cloud, String name) throws CommandException {
        PlayerSnapshot player = cloud.hub().players().byName(name);
        if (player == null) {
            throw new CommandException(name + " ist nicht online");
        }
        return player;
    }

    private record Players(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "players";
        }

        @Override
        public List<String> aliases() {
            return List.of("glist");
        }

        @Override
        public String description() {
            return "Zeigt die Spieler im Netzwerk";
        }

        @Override
        public List<String> usage() {
            return List.of("[server|task:<task>]");
        }

        @Override
        public boolean modifies() {
            return false;
        }

        @Override
        public void execute(CommandSource source, List<String> args) {
            Hub hub = this.cloud.hub();
            if (args.isEmpty()) {
                source.send(hl(hub.players().size()) + " Spieler online");
                for (CloudServer server : this.cloud.servers().servers()) {
                    List<PlayerSnapshot> players = hub.players().onServer(server.name());
                    if (!players.isEmpty()) {
                        source.send(entry(hl(server.name()) + " " + muted("(" + players.size() + ")") + " "
                                + String.join(", ", players.stream().map(PlayerSnapshot::name).toList())));
                    }
                }
                return;
            }
            String target = args.getFirst();
            List<PlayerSnapshot> players = target.toLowerCase(Locale.ROOT).startsWith("task:")
                    ? hub.players().onTask(target.substring("task:".length()))
                    : hub.players().onServer(target);
            source.send(hl(players.size()) + " Spieler auf " + hl(target) + (players.isEmpty() ? ""
                    : " " + muted("●") + " " + String.join(", ", players.stream().map(PlayerSnapshot::name).toList())));
        }

        @Override
        public List<String> complete(List<String> args) {
            if (args.size() != 1) {
                return List.of();
            }
            List<String> candidates = new ArrayList<>(Completions.servers(this.cloud));
            Completions.tasks(this.cloud).forEach(task -> candidates.add("task:" + task));
            return candidates;
        }
    }

    private record PlayerInfo(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "player";
        }

        @Override
        public String description() {
            return "Zeigt, wo ein Spieler ist";
        }

        @Override
        public List<String> usage() {
            return List.of("<spieler>");
        }

        @Override
        public boolean modifies() {
            return false;
        }

        @Override
        public void execute(CommandSource source, List<String> args) throws CommandException {
            if (args.isEmpty()) {
                throw this.usageError();
            }
            PlayerSnapshot player = player(this.cloud, args.getFirst());
            Duration online = Duration.ofMillis(Math.max(0, System.currentTimeMillis() - player.joinedAt()));
            source.send(field("Spieler", player.name()) + " " + muted("(" + player.uniqueId() + ")"));
            source.send(field("Server", player.server() != null ? player.server() : "verbindet gerade"));
            source.send(field("Proxy", player.proxy()));
            source.send(field("Online", online.toHours() + " h " + online.toMinutesPart() + " min"));
        }

        @Override
        public List<String> complete(List<String> args) {
            return args.size() == 1 ? playerNames(this.cloud) : List.of();
        }
    }

    private record Send(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "send";
        }

        @Override
        public String description() {
            return "Sendet Spieler auf einen Server";
        }

        @Override
        public List<String> usage() {
            return List.of("<spieler|server:<server>|task:<task>|all> <server|lobby>");
        }

        @Override
        public void execute(CommandSource source, List<String> args) throws CommandException {
            if (args.size() < 2) {
                throw this.usageError();
            }
            String who = args.get(0);
            String where = args.get(1);
            String target = null;
            if (!where.equalsIgnoreCase("lobby")) {
                CloudServer server = this.cloud.servers().server(where);
                if (server == null || server.task().isProxy()) {
                    throw new CommandException("Unbekannter Server: " + where);
                }
                target = server.name();
            }
            String lower = who.toLowerCase(Locale.ROOT);
            List<PlayerSnapshot> players;
            if (lower.equals("all")) {
                players = this.cloud.hub().players().all();
            } else if (lower.startsWith("server:")) {
                players = this.cloud.hub().players().onServer(who.substring("server:".length()));
            } else if (lower.startsWith("task:")) {
                players = this.cloud.hub().players().onTask(who.substring("task:".length()));
            } else {
                players = List.of(player(this.cloud, who));
            }
            for (PlayerSnapshot player : players) {
                this.cloud.hub().connect(player.uniqueId(), target);
            }
            source.send(hl(players.size()) + " Spieler " + (players.size() == 1 ? "wird" : "werden") + " "
                    + (target != null ? "nach " + hl(target) : "in die " + hl("Lobby")) + " gesendet");
        }

        @Override
        public List<String> complete(List<String> args) {
            return switch (args.size()) {
                case 1 -> {
                    List<String> candidates = new ArrayList<>(playerNames(this.cloud));
                    candidates.add("all");
                    Completions.servers(this.cloud).forEach(server -> candidates.add("server:" + server));
                    Completions.tasks(this.cloud).forEach(task -> candidates.add("task:" + task));
                    yield candidates;
                }
                case 2 -> {
                    List<String> candidates = new ArrayList<>(Completions.servers(this.cloud));
                    candidates.add("lobby");
                    yield candidates;
                }
                default -> List.of();
            };
        }
    }

    private record Kick(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "kick";
        }

        @Override
        public String description() {
            return "Wirft einen Spieler aus dem Netzwerk";
        }

        @Override
        public List<String> usage() {
            return List.of("<spieler> [grund ...]");
        }

        @Override
        public void execute(CommandSource source, List<String> args) throws CommandException {
            if (args.isEmpty()) {
                throw this.usageError();
            }
            PlayerSnapshot player = player(this.cloud, args.getFirst());
            String reason = args.size() > 1 ? String.join(" ", args.subList(1, args.size())) : null;
            String text = "Du wurdest vom Netzwerk geworfen" + (reason != null ? "\nGrund: " + reason : "");
            this.cloud.hub().kick(player.uniqueId(), ChatJson.plain(text, "red"));
            source.send(hl(player.name()) + " wurde gekickt");
        }

        @Override
        public List<String> complete(List<String> args) {
            return args.size() == 1 ? playerNames(this.cloud) : List.of();
        }
    }

    private record Alert(CrimxCloud cloud) implements Command {

        @Override
        public String name() {
            return "alert";
        }

        @Override
        public List<String> aliases() {
            return List.of("broadcast");
        }

        @Override
        public String description() {
            return "Sendet eine Nachricht an alle Spieler";
        }

        @Override
        public List<String> usage() {
            return List.of("<nachricht ...>");
        }

        @Override
        public void execute(CommandSource source, List<String> args) throws CommandException {
            if (args.isEmpty()) {
                throw this.usageError();
            }
            String message = String.join(" ", args);
            this.cloud.hub().broadcastChat(ChatJson.network(message));
            source.send("Gesendet an " + hl(this.cloud.hub().players().size()) + " Spieler " + muted("●") + " " + message);
        }
    }
}
