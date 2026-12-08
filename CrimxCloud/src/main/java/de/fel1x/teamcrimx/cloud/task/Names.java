package de.fel1x.teamcrimx.cloud.task;

import java.util.regex.Pattern;

/**
 * Names become folder and file names, so only simple characters are allowed (no path traversal).
 */
public final class Names {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_\\-]{1,32}");
    private static final Pattern TEMPLATE = Pattern.compile("[A-Za-z0-9_\\-]{1,32}/[A-Za-z0-9_\\-]{1,32}");

    private Names() {
    }

    /** Task and group names: letters, digits, {@code _} and {@code -}, at most 32 */
    public static boolean isValid(String name) {
        return NAME.matcher(name).matches();
    }

    /** Templates: {@code <prefix>/<name>}, e.g. {@code bedwars/default} */
    public static boolean isValidTemplate(String template) {
        return TEMPLATE.matcher(template).matches();
    }
}
