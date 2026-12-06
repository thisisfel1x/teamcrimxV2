package de.fel1x.teamcrimx.crimxapi.match;

/**
 * Life cycle of a match (one round on a game server).
 */
public enum MatchState {

    /** worlds are being loaded, players who are sent to it wait until it is ready */
    LOADING,
    /** waiting lobby, players can join */
    WAITING,
    /** the round runs, only spectators and returning players can join */
    RUNNING,
    /** results and ending countdown, nobody can join */
    ENDING;

    public boolean isJoinable() {
        return this == LOADING || this == WAITING;
    }
}
