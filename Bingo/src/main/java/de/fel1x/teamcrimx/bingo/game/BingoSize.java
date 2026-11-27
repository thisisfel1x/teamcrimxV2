package de.fel1x.teamcrimx.bingo.game;

import org.jetbrains.annotations.Nullable;

/**
 * Server sizes: {@code <teams>x<players per team>}. The size is chosen when the server starts.
 */
public enum BingoSize {

    SIZE_2x1(2, 1),
    SIZE_4x1(4, 1),
    SIZE_8x1(8, 1),
    SIZE_16x1(16, 1),
    SIZE_2x2(2, 2),
    SIZE_4x2(4, 2);

    private final int teams;
    private final int teamSize;

    BingoSize(int teams, int teamSize) {
        this.teams = teams;
        this.teamSize = teamSize;
    }

    public static @Nullable BingoSize byName(@Nullable String name) {
        for (BingoSize size : values()) {
            if (size.getName().equalsIgnoreCase(name)) {
                return size;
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

    /** @return players needed to start the countdown: two full teams */
    public int getMinPlayers() {
        return Math.max(2, this.teamSize * 2);
    }
}
