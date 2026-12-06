package de.fel1x.teamcrimx.mlgwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTimer;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.TntMadnessGameType;
import org.bukkit.Sound;

/**
 * Protection time: players can loot and build, but not hurt each other.
 */
public class PreGameTimer extends MatchTimer<MlgWarsMatch, Gamestate> {

    private int countdown;

    public PreGameTimer(MlgWarsMatch match) {
        super(match, Gamestate.PREGAME, 20L);
        this.countdown = match.getGameType() instanceof TntMadnessGameType ? 10 : 40;
    }

    @Override
    protected void tick() {
        switch (this.countdown) {
            case 30, 20, 10, 5, 4, 3, 2, 1 -> {
                this.match.broadcast(Messages.info(Prefix.MLGWARS, "Die Schutzzeit endet in ", seconds(this.countdown)));
                playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 1.5f);
            }
            case 0 -> {
                this.match.broadcast(Messages.error(Prefix.MLGWARS, "Die Schutzzeit ist vorbei! Kämpft!"));
                playSound(Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1f, 1.5f);
                this.match.startTimer(new InGameTimer(this.match));
                return;
            }
            default -> {
            }
        }

        InGameTimer.updatePlayers(this.match);
        this.countdown--;
    }
}
