package de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types;

import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.GameType;

public class SoloGameType extends GameType {

    public SoloGameType(MlgWarsMatch match) {
        super(match);
    }

    @Override
    public String getGameTypeName() {
        return "Solo";
    }

}
