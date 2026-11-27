package de.fel1x.teamcrimx.bingo.timer;

import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.bingo.Bingo;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;

/**
 * Players are on the map but cannot move yet. Time to look at the card.
 */
public class PreGameTimer extends GameTimer<Bingo, Gamestate> {

    private int countdown = 15;

    public PreGameTimer(Bingo bingo) {
        super(bingo, Gamestate.PREGAME);
    }

    @Override
    protected void tick() {
        switch (this.countdown) {
            case 15 -> {
                Bukkit.broadcast(Messages.info(Prefix.BINGO, "Halte die ", Messages.hl("Bingo-Karte"), " in der Hand, um deine Items zu sehen"));
                Bukkit.broadcast(Messages.info(Prefix.BINGO, Messages.hl("/backpack"), " öffnet den Rucksack deines Teams"));
            }
            case 10, 5, 4 -> Bukkit.broadcast(Messages.info(Prefix.BINGO, "Das Spiel startet in ", seconds(this.countdown)));
            case 3, 2, 1 -> {
                Bukkit.broadcast(Messages.info(Prefix.BINGO, "Das Spiel startet in ", seconds(this.countdown)));
                NamedTextColor color = this.countdown == 3 ? NamedTextColor.GREEN
                        : this.countdown == 2 ? NamedTextColor.YELLOW : NamedTextColor.RED;
                Titles.sendTitle(Bukkit.getServer(), Component.text(this.countdown, color), 0, 25, 5);
                playSound(Sound.BLOCK_NOTE_BLOCK_PLING, 0.75f);
            }
            case 0 -> {
                Titles.send(Bukkit.getServer(), Component.text("Viel Glück", NamedTextColor.GREEN),
                        Component.text("Das Spiel beginnt", NamedTextColor.GRAY), 0, 40, 10);
                playSound(Sound.ENTITY_PLAYER_LEVELUP, 0.5f);
                this.plugin.startTimer(new InGameTimer(this.plugin));
                return;
            }
            default -> {
            }
        }
        this.countdown--;
    }
}
