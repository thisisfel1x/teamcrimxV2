package de.fel1x.teamcrimx.forceitembattle.game;

import de.fel1x.teamcrimx.forceitembattle.team.TeamColor;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Size of a server: {@code <teams>x<players per team>}. Chosen when the server starts; besides the sizes of the
 * lobby NPC an admin can start any size up to {@link #MAX_TEAMS}x{@link #MAX_TEAM_SIZE}.
 */
public record GameSize(int teams, int teamSize) {

    public static final int MAX_TEAMS = TeamColor.values().length;
    public static final int MAX_TEAM_SIZE = 16;

    public GameSize {
        if (teams < 1 || teams > MAX_TEAMS || teamSize < 1 || teamSize > MAX_TEAM_SIZE) {
            throw new IllegalArgumentException("Invalid size " + teams + "x" + teamSize);
        }
    }

    /**
     * @return the size of {@code "8x2"}, {@code null} if the text is no valid size
     */
    public static @Nullable GameSize parse(@Nullable String text) {
        if (text == null) {
            return null;
        }
        String[] split = text.trim().toLowerCase(Locale.ROOT).split("x");
        if (split.length != 2) {
            return null;
        }
        try {
            int teams = Integer.parseInt(split[0]);
            int teamSize = Integer.parseInt(split[1]);
            if (teams < 1 || teams > MAX_TEAMS || teamSize < 1 || teamSize > MAX_TEAM_SIZE) {
                return null;
            }
            return new GameSize(teams, teamSize);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /** @return {@code 8x2} */
    public String getName() {
        return this.teams + "x" + this.teamSize;
    }

    public int getSlots() {
        return this.teams * this.teamSize;
    }

    /** @return players needed to start the countdown: two full teams (at most every slot) */
    public int getMinPlayers() {
        return Math.min(Math.max(2, this.teamSize * 2), this.getSlots());
    }
}
