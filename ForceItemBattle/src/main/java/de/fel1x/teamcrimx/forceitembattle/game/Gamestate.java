package de.fel1x.teamcrimx.forceitembattle.game;

public enum Gamestate {

    /** Waiting for players */
    IDLE,
    /** Countdown is running */
    LOBBY,
    /** Players are at the spawn of the game world but frozen */
    PREGAME,
    INGAME,
    /** The teams and their items are revealed one after another */
    RESULTS,
    /** Countdown until everybody is sent to a lobby */
    ENDING;

    public boolean isLobbyPhase() {
        return this == IDLE || this == LOBBY;
    }

    public boolean isRunning() {
        return this == PREGAME || this == INGAME;
    }

    public boolean isOver() {
        return this == RESULTS || this == ENDING;
    }
}
