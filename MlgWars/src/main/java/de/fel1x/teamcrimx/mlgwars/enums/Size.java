package de.fel1x.teamcrimx.mlgwars.enums;

import org.jetbrains.annotations.Nullable;

/**
 * Map sizes: {@code <teams>x<players per team>}.
 */
public enum Size {

    SIZE_8x1("8x1", 1, 8),
    SIZE_12x1("12x1", 1, 12),
    SIZE_16x1("16x1", 1, 16),
    SIZE_24x1("24x1", 1, 24),
    SIZE_8x2("8x2", 2, 8),
    SIZE_12x2("12x2", 2, 12),
    SIZE_8x3("8x3", 3, 8);

    private final String name;
    private final int teamSize;
    private final int maxTeams;

    Size(String name, int teamSize, int maxTeams) {
        this.name = name;
        this.teamSize = teamSize;
        this.maxTeams = maxTeams;
    }

    public static @Nullable Size byName(@Nullable String name) {
        for (Size size : values()) {
            if (size.name.equalsIgnoreCase(name)) {
                return size;
            }
        }
        return null;
    }

    public String getName() {
        return this.name;
    }

    /** @return total number of players */
    public int getSize() {
        return this.teamSize * this.maxTeams;
    }

    public int getTeamSize() {
        return this.teamSize;
    }

    public int getMaxTeams() {
        return this.maxTeams;
    }
}
