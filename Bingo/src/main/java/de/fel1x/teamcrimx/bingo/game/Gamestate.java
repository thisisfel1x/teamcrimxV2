package de.fel1x.teamcrimx.bingo.game;

public enum Gamestate {

    /** The game world is being generated - nobody can join yet */
    PREPARING,
    /** Waiting for players */
    IDLE,
    /** Countdown is running */
    LOBBY,
    /** Players are on the map but frozen */
    PREGAME,
    INGAME,
    ENDING;

    public boolean isLobbyPhase() {
        return this == IDLE || this == LOBBY;
    }

    public boolean isRunning() {
        return this == PREGAME || this == INGAME;
    }
}
