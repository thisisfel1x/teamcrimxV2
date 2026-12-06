package de.fel1x.teamcrimx.keksturm.config;

/**
 * The configurable names of the two tower NPCs, read once when the plugin starts.
 */
public final class Names {

    private static String builder = "Baumeister";
    private static String apprentice = "Lehrling";

    private Names() {
    }

    static void init(String builderName, String apprenticeName) {
        builder = builderName;
        apprentice = apprenticeName;
    }

    /** @return name of the NPC who takes the cookies for the tower */
    public static String builder() {
        return builder;
    }

    /** @return name of the NPC who builds the tower */
    public static String apprentice() {
        return apprentice;
    }
}
