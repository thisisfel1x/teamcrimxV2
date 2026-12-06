package de.fel1x.teamcrimx.mlgwars.gamestate;

public class GamestateHandler {

    private Gamestate gamestate = Gamestate.PREPARING;

    public Gamestate getGamestate() {
        return this.gamestate;
    }

    public void setGamestate(Gamestate gamestate) {
        this.gamestate = gamestate;
    }

    /** @return {@code true} before the round started */
    public boolean isLobbyPhase() {
        return this.gamestate == Gamestate.IDLE || this.gamestate == Gamestate.LOBBY;
    }

    /** @return {@code true} from the start countdown until somebody won */
    public boolean isRunning() {
        return this.gamestate == Gamestate.DELAY || this.gamestate == Gamestate.PREGAME
                || this.gamestate == Gamestate.INGAME;
    }
}
