package de.fel1x.teamcrimx.mlgwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.maphandler.gametype.types.TntMadnessGameType;
import org.bukkit.Bukkit;
import org.bukkit.Sound;

/**
 * Protection time: players can loot and build, but not hurt each other.
 */
public class PreGameTimer extends GameTimer<MlgWars, Gamestate> {

    private int countdown;

    public PreGameTimer(MlgWars mlgWars) {
        super(mlgWars, Gamestate.PREGAME, 20L);
        this.countdown = mlgWars.getGameType() instanceof TntMadnessGameType ? 10 : 40;
    }

    @Override
    protected void tick() {
        switch (this.countdown) {
            case 30, 20, 10, 5, 4, 3, 2, 1 -> {
                Bukkit.broadcast(Messages.info(Prefix.MLGWARS, "Die Schutzzeit endet in ", seconds(this.countdown)));
                playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 1.5f);
            }
            case 0 -> {
                Bukkit.broadcast(Messages.error(Prefix.MLGWARS, "Die Schutzzeit ist vorbei! Kämpft!"));
                playSound(Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1f, 1.5f);
                this.plugin.startTimer(new InGameTimer(this.plugin));
                return;
            }
            default -> {
            }
        }

        InGameTimer.updatePlayers(this.plugin);
        this.countdown--;
    }
}
