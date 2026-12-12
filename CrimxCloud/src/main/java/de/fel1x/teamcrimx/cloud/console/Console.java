package de.fel1x.teamcrimx.cloud.console;

import de.fel1x.teamcrimx.cloud.command.CommandManager;
import de.fel1x.teamcrimx.cloud.command.CommandSource;
import de.fel1x.teamcrimx.cloud.protocol.CommandText;
import de.fel1x.teamcrimx.cloud.server.CloudServer;
import org.jetbrains.annotations.Nullable;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.reader.impl.LineReaderImpl;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The console of the controller (JLine): history, tab completion, log above the prompt. With
 * {@code screen <server>} it shows the output of a server and sends input to it until
 * {@code leave} or Ctrl+C.
 */
public final class Console implements CommandSource {

    private static final String PROMPT = "crimxcloud > ";
    private static volatile @Nullable Console current;

    private final Terminal terminal;
    private final LineReader reader;
    private final CommandManager commands;
    private final Runnable onEnd;
    private volatile boolean running = true;
    private volatile @Nullable CloudServer attached;
    private final Consumer<String> screen = this::print;
    /** colors only on a real terminal, not when the output goes into a file */
    private final boolean colored = isTerminal();

    private static final String ANSI_RESET = "\u001B[0m";
    private static final String ANSI_YELLOW = "\u001B[33m";
    private static final String ANSI_GRAY = "\u001B[90m";
    private static final String ANSI_RED = "\u001B[31m";

    public Console(Path directory, CommandManager commands, Runnable onEnd) throws IOException {
        this.commands = commands;
        this.onEnd = onEnd;
        this.terminal = TerminalBuilder.builder().name("CrimxCloud").system(true).build();
        this.reader = LineReaderBuilder.builder()
                .terminal(this.terminal)
                .appName("CrimxCloud")
                .variable(LineReader.HISTORY_FILE, directory.resolve(".console_history"))
                .variable(LineReader.HISTORY_SIZE, 500)
                .completer((reader, line, candidates) -> {
                    if (this.attached != null) {
                        return;
                    }
                    List<String> words = new ArrayList<>(line.words().subList(0, line.wordIndex() + 1));
                    words.set(words.size() - 1, line.word().substring(0, line.wordCursor()));
                    this.commands.complete(words).forEach(value -> candidates.add(new org.jline.reader.Candidate(value)));
                })
                .build();
        current = this;
    }

    public static @Nullable Console current() {
        return current;
    }

    /** Reads and runs commands until the console ends; blocks */
    public void run() {
        while (this.running) {
            CloudServer server = this.attached;
            String prompt = server != null ? server.name() + " > " : PROMPT;
            String line;
            try {
                line = this.reader.readLine(prompt);
            } catch (UserInterruptException exception) {
                if (this.attached != null) {
                    this.leaveScreen();
                } else {
                    this.send("Mit 'shutdown' fährst du die Cloud herunter");
                }
                continue;
            } catch (IllegalStateException exception) {
                // 'shutdown' runs on its own thread and closes the terminal while this one waits for input
                if (!this.running) {
                    return;
                }
                throw exception;
            } catch (EndOfFileException exception) {
                if (!isTerminal()) {
                    // started without a terminal (systemd, nohup): keep running, stop with SIGTERM
                    this.send("Keine Konsole angeschlossen - Steuerung über Panel und /cloud, beenden mit SIGTERM");
                    this.waitForever();
                    return;
                }
                this.onEnd.run();
                return;
            }
            // the screen may have ended while the admin typed (server stopped)
            if (server != null && this.attached != server) {
                server = null;
            }
            if (server != null) {
                if (line.strip().equalsIgnoreCase("leave")) {
                    this.leaveScreen();
                } else if (!line.isBlank() && !server.sendCommand(line)) {
                    this.send(server.name() + " läuft nicht mehr");
                    this.leaveScreen();
                }
                continue;
            }
            this.commands.dispatch(this, line);
        }
    }

    /**
     * Asks for input on the console thread (only from a command that runs there).
     *
     * @param mask {@code true} for passwords: the input is not shown and not kept in the history
     * @return {@code null} if the admin cancelled with Ctrl+C
     */
    public @Nullable String ask(String prompt, boolean mask) {
        try {
            // without a terminal nothing echoes the input anyway, and JLine's masked dumb mode
            // redraws the prompt in a busy loop
            if (!mask || !isTerminal()) {
                return this.reader.readLine(prompt);
            }
            // passwords never end up in .console_history
            this.reader.setVariable(LineReader.DISABLE_HISTORY, true);
            try {
                return this.reader.readLine(prompt, '*');
            } finally {
                this.reader.setVariable(LineReader.DISABLE_HISTORY, false);
            }
        } catch (UserInterruptException | EndOfFileException exception) {
            return null;
        }
    }

    private static boolean isTerminal() {
        java.io.Console console = System.console();
        return console != null && console.isTerminal();
    }

    private void waitForever() {
        try {
            Thread.currentThread().join();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    // ---------------------------------------------------------------- screen

    /** Shows the console of the server until {@code leave} */
    public void enterScreen(CloudServer server) {
        this.leaveScreen();
        this.send("Konsole von " + CommandText.hl(server.name()) + " " + CommandText.muted("('leave' oder Strg+C kehrt zurück)"));
        server.recentLines().forEach(this::print);
        server.addScreen(this.screen);
        this.attached = server;
        // a server that stops or crashes ends its screen, the prompt goes back to the controller
        Process process = server.process();
        if (process != null) {
            process.onExit().thenRun(() -> {
                if (this.attached == server) {
                    this.leaveScreen(CommandText.hl(server.name()) + " wurde beendet, zurück in der Konsole der Cloud");
                    this.redrawPrompt();
                }
            });
        }
    }

    public void leaveScreen() {
        CloudServer server = this.attached;
        if (server != null) {
            this.leaveScreen("Konsole von " + CommandText.hl(server.name()) + " verlassen");
        }
    }

    private synchronized void leaveScreen(String message) {
        CloudServer server = this.attached;
        if (server != null) {
            server.removeScreen(this.screen);
            this.attached = null;
            this.send(message);
        }
    }

    // the prompt still names the server while the reader waits for input
    private void redrawPrompt() {
        if (!this.reader.isReading()) {
            return;
        }
        try {
            if (this.reader instanceof LineReaderImpl impl) {
                impl.setPrompt(PROMPT);
            }
            this.reader.callWidget(LineReader.REDRAW_LINE);
            this.reader.callWidget(LineReader.REDISPLAY);
        } catch (RuntimeException exception) {
            // only cosmetic: the next prompt is right in any case
        }
    }

    // ---------------------------------------------------------------- output

    public void print(String line) {
        if (this.reader.isReading()) {
            this.reader.printAbove(line);
        } else {
            this.terminal.writer().println(line);
            this.terminal.writer().flush();
        }
    }

    @Override
    public String name() {
        return "Konsole";
    }

    @Override
    public void send(String message) {
        this.print(this.colored ? ansi(message) : CommandText.clean(message));
    }

    // markers of CommandText as terminal colors
    private static String ansi(String line) {
        boolean error = CommandText.isError(line);
        String base = error ? ANSI_RED : ANSI_RESET;
        StringBuilder builder = new StringBuilder(line.length() + 16).append(base);
        for (int i = error ? 1 : 0; i < line.length(); i++) {
            char c = line.charAt(i);
            switch (c) {
                case CommandText.HIGHLIGHT -> builder.append(ANSI_YELLOW);
                case CommandText.MUTED -> builder.append(ANSI_GRAY);
                case CommandText.RESET -> builder.append(ANSI_RESET).append(error ? ANSI_RED : "");
                default -> builder.append(c);
            }
        }
        return builder.append(ANSI_RESET).toString();
    }

    /** Ends the read loop and gives the terminal back */
    public void close() {
        this.running = false;
        current = null;
        try {
            this.terminal.close();
        } catch (IOException ignored) {
            // the process is ending
        }
    }
}
