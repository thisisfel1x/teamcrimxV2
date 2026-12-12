package de.fel1x.teamcrimx.cloud.command;

import de.fel1x.teamcrimx.cloud.CrimxCloud;
import de.fel1x.teamcrimx.cloud.console.Console;
import de.fel1x.teamcrimx.cloud.panel.PanelUser;
import de.fel1x.teamcrimx.cloud.panel.PasswordHasher;
import de.fel1x.teamcrimx.cloud.panel.Role;
import de.fel1x.teamcrimx.cloud.panel.Totp;
import de.fel1x.teamcrimx.cloud.panel.UserStore;
import de.fel1x.teamcrimx.cloud.task.Names;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

import static de.fel1x.teamcrimx.cloud.protocol.CommandText.hl;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.field;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.entry;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.join;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.muted;
import static de.fel1x.teamcrimx.cloud.protocol.CommandText.error;

/**
 * {@code user list|create|delete|password|role|2fa|unlock} - accounts of the web panel. Only on the
 * console: passwords and 2FA secrets must not go through the chat or the panel.
 */
public final class UserCommand implements Command {

    private final CrimxCloud cloud;

    public UserCommand(CrimxCloud cloud) {
        this.cloud = cloud;
    }

    @Override
    public String name() {
        return "user";
    }

    @Override
    public List<String> aliases() {
        return List.of("users");
    }

    @Override
    public String description() {
        return "Konten des Web-Panels (nur Konsole)";
    }

    @Override
    public List<String> usage() {
        return List.of("list", "create <name> <admin|viewer>", "delete <name>", "password <name>",
                "role <name> <admin|viewer>", "2fa <name> [aus]", "unlock <name>");
    }

    @Override
    public void execute(CommandSource source, List<String> args) throws CommandException {
        if (!(source instanceof Console console)) {
            throw new CommandException("Konten verwaltest du nur in der Konsole von CrimxCloud");
        }
        if (args.isEmpty()) {
            throw this.usageError();
        }
        UserStore users = this.cloud.users();
        try {
            switch (args.getFirst().toLowerCase(Locale.ROOT)) {
                case "list" -> {
                    List<PanelUser> all = users.all();
                    if (all.isEmpty()) {
                        console.send("Keine Konten - leg eines mit 'user create <name> admin' an");
                    }
                    all.forEach(user -> console.send(entry(hl(user.name()) + " " + muted("(" + user.role().id() + (user.hasTotp() ? ", 2FA" : "") + ")"))));
                }
                case "create" -> {
                    if (args.size() < 3) {
                        throw this.usageError();
                    }
                    Role role = this.role(args.get(2));
                    // checked again by create, but before typing the password twice
                    if (!Names.isValid(args.get(1))) {
                        throw new CommandException("Ungültiger Name: nur Buchstaben, Ziffern, _ und -, höchstens 32 Zeichen");
                    }
                    if (users.get(args.get(1)) != null) {
                        throw new CommandException("Das Konto " + args.get(1) + " gibt es schon");
                    }
                    String password = this.askPassword(console);
                    PanelUser user = users.create(args.get(1), password, role);
                    console.send("Konto " + hl(user.name()) + " " + muted("(" + role.id() + ")") + " angelegt " + muted("●") + " 2FA mit " + hl("user 2fa " + user.name()));
                }
                case "delete" -> {
                    PanelUser user = this.user(args);
                    users.delete(user.name());
                    this.cloud.panel().sessions().removeUser(user.name());
                    console.send("Konto " + hl(user.name()) + " gelöscht");
                }
                case "password" -> {
                    PanelUser user = this.user(args);
                    String password = this.askPassword(console);
                    users.update(user.withPassword(PasswordHasher.hash(password)));
                    this.cloud.panel().sessions().removeUser(user.name());
                    console.send("Passwort von " + hl(user.name()) + " geändert, alle Sitzungen beendet");
                }
                case "role" -> {
                    PanelUser user = this.user(args);
                    if (args.size() < 3) {
                        throw this.usageError();
                    }
                    Role role = this.role(args.get(2));
                    users.update(user.withRole(role));
                    this.cloud.panel().sessions().removeUser(user.name());
                    console.send(hl(user.name()) + " ist jetzt " + hl(role.id()));
                }
                case "2fa" -> {
                    PanelUser user = this.user(args);
                    if (args.size() > 2 && args.get(2).equalsIgnoreCase("aus")) {
                        users.update(user.withTotp(null));
                        console.send("2FA von " + hl(user.name()) + " ist aus");
                        return;
                    }
                    String secret = Totp.newSecret();
                    console.send("Trage den Schlüssel in deiner Authenticator-App ein:");
                    console.send(field("Schlüssel", secret));
                    console.send(field("Link", Totp.uri(user.name(), secret)));
                    String code = console.ask("Code aus der App zur Bestätigung: ", false);
                    long step = code != null ? Totp.verify(secret, code.strip(), 0L) : -1;
                    if (step < 0) {
                        throw new CommandException("Code falsch, 2FA bleibt " + (user.hasTotp() ? "wie bisher" : "aus"));
                    }
                    users.update(user.withTotp(secret).withLastTotpStep(step));
                    this.cloud.panel().sessions().removeUser(user.name());
                    console.send("2FA für " + hl(user.name()) + " ist an");
                }
                case "unlock" -> {
                    PanelUser user = this.user(args);
                    this.cloud.panel().sessions().unlock(user.name());
                    console.send(hl(user.name()) + " ist entsperrt");
                }
                default -> throw this.usageError();
            }
        } catch (IllegalArgumentException exception) {
            throw new CommandException(exception.getMessage());
        } catch (IOException exception) {
            throw new CommandException("Speichern fehlgeschlagen: " + exception.getMessage());
        }
    }

    private String askPassword(Console console) throws CommandException {
        String password = console.ask("Passwort: ", true);
        if (password == null) {
            throw new CommandException("Abgebrochen");
        }
        UserStore.checkPassword(password);
        String repeated = console.ask("Passwort wiederholen: ", true);
        if (!password.equals(repeated)) {
            throw new CommandException("Die Passwörter stimmen nicht überein");
        }
        return password;
    }

    private PanelUser user(List<String> args) throws CommandException {
        if (args.size() < 2) {
            throw this.usageError();
        }
        PanelUser user = this.cloud.users().get(args.get(1));
        if (user == null) {
            throw new CommandException("Unbekanntes Konto: " + args.get(1));
        }
        return user;
    }

    private Role role(String id) throws CommandException {
        Role role = Role.byId(id);
        if (role == null) {
            throw new CommandException("Rolle admin oder viewer");
        }
        return role;
    }

    @Override
    public List<String> complete(List<String> args) {
        if (args.size() == 1) {
            return List.of("list", "create", "delete", "password", "role", "2fa", "unlock");
        }
        String sub = args.getFirst().toLowerCase(Locale.ROOT);
        if (args.size() == 2 && !sub.equals("create") && !sub.equals("list")) {
            return this.cloud.users().all().stream().map(PanelUser::name).toList();
        }
        if (args.size() == 3 && (sub.equals("create") || sub.equals("role"))) {
            return List.of("admin", "viewer");
        }
        if (args.size() == 3 && sub.equals("2fa")) {
            return List.of("aus");
        }
        return List.of();
    }
}
