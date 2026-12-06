package de.fel1x.teamcrimx.keksturm.game;

public enum Gamestate {

    /** The map is being loaded - nobody can join yet */
    PREPARING,
    /** Waiting for players */
    IDLE,
    /** Countdown is running */
    LOBBY,
    INGAME,
    ENDING,
    /** Setup server: no games, only map setup */
    SETUP;

    public boolean isLobbyPhase() {
        return this == IDLE || this == LOBBY;
    }
}
