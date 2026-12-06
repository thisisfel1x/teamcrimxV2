package de.fel1x.teamcrimx.crimxpaper.game;

import de.fel1x.teamcrimx.crimxapi.CrimxAPI;

/**
 * Game servers an admin started for setting up (lobby: {@code /setupserver <spiel>}). They are
 * started with the start property {@value #PROPERTY}, play no rounds and are never chosen by the
 * quick join - no config file has to be changed for this.
 */
public final class SetupMode {

    /** start property of a server started in setup mode */
    public static final String PROPERTY = "setup";

    private SetupMode() {
    }

    /** @return {@code true} if this server was started in setup mode */
    public static boolean isRequested() {
        Object value = CrimxAPI.get().network().getStartProperties().get(PROPERTY);
        return value instanceof Boolean flag ? flag : value != null && Boolean.parseBoolean(value.toString());
    }
}
