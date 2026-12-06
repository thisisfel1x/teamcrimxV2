package de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types;

import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;

public class TournamentTntMadnessGameType extends Tournament {

    private final TntMadnessGameType tntMadnessGameType;

    public TournamentTntMadnessGameType(MlgWarsMatch match) {
        super(match);
        this.tntMadnessGameType = new TntMadnessGameType(match);
    }

    @Override
    public ArrayList<ItemStack> getTierOneItems() {
        return this.tntMadnessGameType.getTierOneItems();
    }

    @Override
    public ArrayList<ItemStack> getTierTwoItems() {
        return this.tntMadnessGameType.getTierTwoItems();
    }

    @Override
    public void gameInit() {
        this.tntMadnessGameType.gameInit();
    }

    @Override
    public void gameTick() {
        this.tntMadnessGameType.gameTick();
    }

    @Override
    public void close() {
        this.tntMadnessGameType.close();
    }
}
