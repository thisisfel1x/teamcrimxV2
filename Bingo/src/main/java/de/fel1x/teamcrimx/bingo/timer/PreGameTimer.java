package de.fel1x.teamcrimx.bingo.timer;

import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTimer;
import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;

/**
 * Players are on the map but cannot move yet. Time to look at the card.
 */
public class PreGameTimer extends MatchTimer<BingoMatch, Gamestate> {

    private int countdown = 15;

    public PreGameTimer(BingoMatch match) {
        super(match, Gamestate.PREGAME);
    }

    @Override
    protected void tick() {
        switch (this.countdown) {
            case 15 -> {
                this.match.broadcast(Messages.info(Prefix.BINGO, "Halte die ", Messages.hl("Bingo-Karte"), " in der Hand, um deine Items zu sehen"));
                this.match.broadcast(Messages.info(Prefix.BINGO, Messages.hl("/backpack"), " öffnet den Rucksack deines Teams"));
            }
            case 10, 5, 4 -> this.match.broadcast(Messages.info(Prefix.BINGO, "Das Spiel startet in ", seconds(this.countdown)));
            case 3, 2, 1 -> {
                this.match.broadcast(Messages.info(Prefix.BINGO, "Das Spiel startet in ", seconds(this.countdown)));
                NamedTextColor color = this.countdown == 3 ? NamedTextColor.GREEN
                        : this.countdown == 2 ? NamedTextColor.YELLOW : NamedTextColor.RED;
                Titles.sendTitle(this.match.audience(), Component.text(this.countdown, color), 0, 25, 5);
                playSound(Sound.BLOCK_NOTE_BLOCK_PLING, 0.75f);
            }
            case 0 -> {
                Titles.send(this.match.audience(), Component.text("Viel Glück", NamedTextColor.GREEN),
                        Component.text("Das Spiel beginnt", NamedTextColor.GRAY), 0, 40, 10);
                playSound(Sound.ENTITY_PLAYER_LEVELUP, 0.5f);
                this.match.startTimer(new InGameTimer(this.match));
                return;
            }
            default -> {
            }
        }
        this.countdown--;
    }
}
