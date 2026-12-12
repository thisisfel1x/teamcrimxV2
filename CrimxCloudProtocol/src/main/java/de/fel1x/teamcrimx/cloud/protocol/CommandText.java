package de.fel1x.teamcrimx.cloud.protocol;

/**
 * Formatting of command output lines. The controller writes plain strings with a few control
 * characters as markers; every output (terminal, web panel, chat on the proxy) turns them into its
 * own colors: highlighted values (yellow in chat), muted parts like the separator dot (dark gray)
 * and error lines (red). Values passed in never contain the markers.
 * <p>
 * Layout of the network: {@code Label ● Wert}, list entries start with the dot, no columns.
 */
public final class CommandText {

    /** starts a highlighted value, ends with {@link #RESET} */
    public static final char HIGHLIGHT = '\u0001';
    /** starts a muted part (separator), ends with {@link #RESET} */
    public static final char MUTED = '\u0002';
    public static final char RESET = '\u0003';
    /** first character of an error line */
    public static final char ERROR = '\u0004';

    /** the dark gray dot */
    public static final String DOT = MUTED + "●" + RESET;

    private CommandText() {
    }

    /** @return the value as a highlighted part */
    public static String hl(Object value) {
        return HIGHLIGHT + clean(String.valueOf(value)) + RESET;
    }

    /** @return the text as a muted part */
    public static String muted(Object value) {
        return MUTED + clean(String.valueOf(value)) + RESET;
    }

    /** @return {@code Label ● Wert} with a highlighted value */
    public static String field(String label, Object value) {
        return label + " " + DOT + " " + hl(value);
    }

    /** @return a list entry: dot, then the text */
    public static String entry(String text) {
        return DOT + " " + text;
    }

    /** @return parts joined by the dot: {@code a ● b ● c} */
    public static String join(String... parts) {
        return String.join(" " + DOT + " ", parts);
    }

    /** @return the text as an error line */
    public static String error(String text) {
        return ERROR + clean(text);
    }

    /** @return the text without any markers */
    public static String clean(String text) {
        StringBuilder builder = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != HIGHLIGHT && c != MUTED && c != RESET && c != ERROR) {
                builder.append(c);
            }
        }
        return builder.toString();
    }

    public static boolean isError(String line) {
        return !line.isEmpty() && line.charAt(0) == ERROR;
    }
}
