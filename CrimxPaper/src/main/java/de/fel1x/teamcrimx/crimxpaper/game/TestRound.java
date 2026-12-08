package de.fel1x.teamcrimx.crimxpaper.game;

import java.util.Map;

/**
 * Test rounds for admins: {@code /start test} or the "Testrunde" entry of the game menu in the
 * lobby. A test round starts with a single player and does not end just because only one team
 * is left when it started that way; otherwise it is a normal round.
 */
public final class TestRound {

    /** match property (match servers) or start property (servers without matches) of a test round */
    public static final String PROPERTY = "test";
    /** argument of {@code /start} */
    public static final String ARGUMENT = "test";

    private TestRound() {
    }

    /** @return {@code true} if the properties ask for a test round ({@code test: true}) */
    public static boolean isRequested(Map<String, Object> properties) {
        Object value = properties.get(PROPERTY);
        return value instanceof Boolean flag ? flag : value != null && Boolean.parseBoolean(value.toString());
    }

    /** @return the permission for test rounds of a game, e.g. {@code bedwars.start.test} */
    public static String permission(String game) {
        return game + ".start.test";
    }
}
