package de.fel1x.teamcrimx.keksturm.arena;

import org.jetbrains.annotations.Nullable;

/**
 * Team layouts: {@code <teams>x<players per team>}. Every map is built for exactly one of them.
 */
public enum Variant {

    V6x1(6, 1),
    V4x2(4, 2),
    V4x3(4, 3);

    private final int teams;
    private final int teamSize;

    Variant(int teams, int teamSize) {
        this.teams = teams;
        this.teamSize = teamSize;
    }

    public static @Nullable Variant byName(@Nullable String name) {
        for (Variant variant : values()) {
            if (variant.getName().equalsIgnoreCase(name)) {
                return variant;
            }
        }
        return null;
    }

    /** @return {@code 4x2} */
    public String getName() {
        return this.teams + "x" + this.teamSize;
    }

    public int getTeams() {
        return this.teams;
    }

    public int getTeamSize() {
        return this.teamSize;
    }

    public int getSlots() {
        return this.teams * this.teamSize;
    }

    /** @return players needed for the countdown: two full teams */
    public int getMinPlayers() {
        return Math.max(2, this.teamSize * 2);
    }
}
