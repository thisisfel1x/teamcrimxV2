package de.fel1x.teamcrimx.cloud.console;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import ch.qos.logback.core.encoder.Encoder;

import java.nio.charset.StandardCharsets;

/**
 * Logback appender that prints above the prompt of the console, so log lines never tear up what
 * the admin is typing. Before the console exists it writes to stdout.
 */
public final class TerminalAppender extends AppenderBase<ILoggingEvent> {

    private Encoder<ILoggingEvent> encoder;

    public void setEncoder(Encoder<ILoggingEvent> encoder) {
        this.encoder = encoder;
    }

    @Override
    public void start() {
        if (this.encoder == null) {
            this.addError("No encoder set for " + this.name);
            return;
        }
        super.start();
    }

    @Override
    protected void append(ILoggingEvent event) {
        String text = new String(this.encoder.encode(event), StandardCharsets.UTF_8).stripTrailing();
        Console console = Console.current();
        if (console != null) {
            console.print(text);
        } else {
            System.out.println(text);
        }
    }
}
