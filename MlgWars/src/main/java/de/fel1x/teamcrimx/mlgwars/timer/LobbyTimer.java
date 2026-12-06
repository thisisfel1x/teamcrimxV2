package de.fel1x.teamcrimx.mlgwars.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.gamestate.Gamestate;
import de.fel1x.teamcrimx.mlgwars.objects.GameMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;

/**
 * Countdown until the round starts. In the last ten seconds map, mode and item multiplier are
 * locked; five seconds before the start the chests are filled.
 */
public class LobbyTimer extends GameTimer<MlgWars, Gamestate> {

    public static final int DEFAULT_COUNTDOWN = 60;
    /** From this second on nothing about the round can be changed anymore */
    public static final int LOCK_SECONDS = 10;

    private int countdown;

    public LobbyTimer(MlgWars mlgWars) {
        this(mlgWars, DEFAULT_COUNTDOWN);
    }

    public LobbyTimer(MlgWars mlgWars, int countdown) {
        super(mlgWars, Gamestate.LOBBY, 20L);
        this.countdown = countdown;
    }

    public int getCountdown() {
        return this.countdown;
    }

    /**
     * Shortens the countdown (never extends it).
     */
    public void shorten(int seconds) {
        this.countdown = Math.min(this.countdown, seconds);
    }

    @Override
    protected void tick() {
        // the vote ends one second before the map is locked, also if the countdown was shortened
        if (this.countdown <= LOCK_SECONDS + 1) {
            this.plugin.finishMapVote();
        }
        // a forced map is still loading: the chests are filled and the round starts once it is there
        if (this.plugin.getMapManager().isLoading() && this.countdown <= 6) {
            return;
        }
        switch (this.countdown) {
            case 60, 50, 40, 30, 20, 10, 5, 4, 3, 2, 1 -> {
                Bukkit.broadcast(Messages.info(Prefix.MLGWARS, "Die Runde startet in ", seconds(this.countdown)));
                playSound(Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 1.5f);
            }
            case 0 -> {
                Bukkit.broadcast(Messages.success(Prefix.MLGWARS, "Die Runde beginnt!"));
                playSound(Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
                this.plugin.startTimer(new DelayTimer(this.plugin));
                return;
            }
            default -> {
            }
        }

        if (this.countdown == LOCK_SECONDS) {
            this.plugin.resolveGameType();
        }
        if (this.countdown == 5) {
            this.plugin.getGameType().fillChests();
            GameMap map = this.plugin.getMapManager().getSelectedMap();
            if (map != null) {
                Titles.send(Bukkit.getServer(), Component.text(map.name(), NamedTextColor.YELLOW),
                        Messages.join(NamedTextColor.GRAY, "Gebaut von ", Messages.hl(map.builder())), 10, 60, 10);
            }
        }

        float progress = Math.min(1f, (float) this.countdown / DEFAULT_COUNTDOWN);
        Bukkit.getOnlinePlayers().forEach(player -> {
            player.setLevel(this.countdown);
            player.setExp(progress);
        });
        this.countdown--;
    }

    @Override
    protected void onStop() {
        Bukkit.getOnlinePlayers().forEach(player -> {
            player.setLevel(0);
            player.setExp(0);
        });
    }
}
