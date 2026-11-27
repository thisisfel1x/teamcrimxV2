package de.fel1x.teamcrimx.bedwars.game;

import org.jetbrains.annotations.Nullable;

/**
 * Team layouts: {@code <teams>x<players per team>}. Every map is built for exactly one of them.
 */
public enum GameMode {

    MODE_4x1(4, 1),
    MODE_4x2(4, 2),
    MODE_4x3(4, 3),
    MODE_4x4(4, 4),
    MODE_8x1(8, 1),
    MODE_8x2(8, 2),
    MODE_16x1(16, 1),
    MODE_16x2(16, 2);

    private final int teams;
    private final int teamSize;

    GameMode(int teams, int teamSize) {
        this.teams = teams;
        this.teamSize = teamSize;
    }

    public static @Nullable GameMode byName(@Nullable String name) {
        for (GameMode mode : values()) {
            if (mode.getName().equalsIgnoreCase(name)) {
                return mode;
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
