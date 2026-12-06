package de.fel1x.teamcrimx.forceitembattle.timer;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import de.fel1x.teamcrimx.forceitembattle.settings.Setting;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;

/**
 * Everybody stands frozen at the spawn of the game world; the round starts after a short countdown.
 */
public class PreGameTimer extends GameTimer<ForceItemBattle, Gamestate> {

    private int countdown = 10;

    public PreGameTimer(ForceItemBattle plugin) {
        super(plugin, Gamestate.PREGAME);
    }

    @Override
    protected void tick() {
        switch (this.countdown) {
            case 10 -> {
                Bukkit.broadcast(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Finde in ", Messages.hl(this.plugin.getDurationMinutes() + " Minuten"),
                        " so viele deiner Items wie möglich"));
                Bukkit.broadcast(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Ein ", Messages.hl("Joker"), " überspringt das gesuchte Item, ",
                        Messages.hl("/itemrecipe"), " zeigt sein Rezept"));
                if (this.plugin.getSettings().isEnabled(Setting.BACKPACK)) {
                    Bukkit.broadcast(Messages.info(Prefix.FORCE_ITEM_BATTLE, Messages.hl("/backpack"), " öffnet den Backpack deines Teams"));
                }
            }
            case 5, 4 -> Bukkit.broadcast(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Das Spiel startet in ", seconds(this.countdown)));
            case 3, 2, 1 -> {
                Bukkit.broadcast(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Das Spiel startet in ", seconds(this.countdown)));
                NamedTextColor color = this.countdown == 3 ? NamedTextColor.GREEN
                        : this.countdown == 2 ? NamedTextColor.YELLOW : NamedTextColor.RED;
                Titles.send(Bukkit.getServer(), Component.text(this.countdown, color),
                        Component.text("Das Spiel beginnt", NamedTextColor.GRAY), 0, 25, 5);
                playSound(Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f + (3 - this.countdown) / 3f);
            }
            case 0 -> {
                Titles.send(Bukkit.getServer(), Component.text("Los", NamedTextColor.GOLD),
                        Component.text("Viel Glück", NamedTextColor.GRAY), 0, 30, 10);
                playSound(Sound.ENTITY_PLAYER_LEVELUP, 1.2f);
                this.plugin.startPlaying();
                return;
            }
            default -> {
            }
        }
        this.countdown--;
    }
}
