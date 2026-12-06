package de.fel1x.teamcrimx.mlgwars.gamestate;

public enum Gamestate {

    /** map and waiting lobby of the match are loading */
    PREPARING,
    IDLE, LOBBY, DELAY, PREGAME, INGAME, ENDING;

    public boolean isInGame(Gamestate gamestate) {
        return gamestate == DELAY || gamestate == PREGAME || gamestate == INGAME;
    }
}
