package de.fel1x.teamcrimx.cloud.command;

/** Wrong input; the message is shown to the source as it is */
public final class CommandException extends Exception {

    public CommandException(String message) {
        super(message, null, false, false);
    }
}
