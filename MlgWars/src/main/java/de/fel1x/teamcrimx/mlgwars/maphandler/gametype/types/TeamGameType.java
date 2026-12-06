package de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types;

import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;

public class TeamGameType extends SoloGameType {

    public TeamGameType(MlgWarsMatch match) {
        super(match);
    }

    @Override
    public String getGameTypeName() {
        return "Team";
    }
}
