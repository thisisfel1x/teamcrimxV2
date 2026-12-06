package de.fel1x.teamcrimx.forceitembattle.timer;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxpaper.game.timer.GameTimer;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.forceitembattle.ForceItemBattle;
import de.fel1x.teamcrimx.forceitembattle.game.FoundItem;
import de.fel1x.teamcrimx.forceitembattle.game.Gamestate;
import de.fel1x.teamcrimx.forceitembattle.team.FibTeam;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;

import java.util.ArrayList;
import java.util.List;

/**
 * Reveals the result team by team, the worst team first and the winner last: every found item of a hidden team
 * is shown as a title, then the team, its rank and its score. Afterwards the ranking is written to the chat.
 * <p>
 * The show is a list of frames of half a second each, an empty frame is a pause.
 */
public class ResultsTimer extends GameTimer<ForceItemBattle, Gamestate> {

    private static final long FRAME_TICKS = 10L;
    /** Pause after the intro and after every team reveal: five seconds */
    private static final int PAUSE_FRAMES = 10;

    private final List<FibTeam> ranking;
    private final List<Runnable> frames = new ArrayList<>();
    private int frame;

    /**
     * @param ranking active teams, best first
     */
    public ResultsTimer(ForceItemBattle plugin, List<FibTeam> ranking) {
        super(plugin, Gamestate.RESULTS, FRAME_TICKS);
        this.ranking = List.copyOf(ranking);
        this.buildFrames();
    }

    private void buildFrames() {
        this.pause(2);
        this.frames.add(() -> {
            Titles.send(Bukkit.getServer(), Component.text("Ergebnisse", NamedTextColor.GOLD), Component.empty(), 20, 60, 20);
            playSound(Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1f);
        });
        this.pause(PAUSE_FRAMES);

        // teams without a single item are only listed in the chat
        List<FibTeam> showcase = this.ranking.stream().filter(team -> team.getFoundCount() > 0).toList().reversed();
        for (FibTeam team : showcase) {
            Component hidden = Component.text("Team ?", team.getColor().getTextColor());
            for (FoundItem item : team.getFound()) {
                Component name = Component.translatable(item.material().translationKey(), NamedTextColor.WHITE);
                Component subtitle = item.joker() ? name.append(Component.text(" (Joker)", NamedTextColor.YELLOW)) : name;
                this.frames.add(() -> {
                    Titles.send(Bukkit.getServer(), hidden, subtitle, 0, 12, 2);
                    playSound(Sound.UI_BUTTON_CLICK, 0.5f, 1.5f);
                });
            }
            int rank = this.ranking.indexOf(team) + 1;
            int count = team.getFoundCount();
            this.frames.add(() -> {
                Titles.send(Bukkit.getServer(),
                        Component.text("#" + rank + " ", NamedTextColor.GRAY).append(team.getDisplayName()),
                        Component.text(count + (count == 1 ? " Item gefunden" : " Items gefunden"), NamedTextColor.WHITE), 20, 60, 20);
                playSound(Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
            });
            this.pause(PAUSE_FRAMES);
        }

        this.frames.add(() -> {
            this.sendRanking();
            this.plugin.afterResults(this.ranking);
        });
    }

    private void pause(int frames) {
        for (int i = 0; i < frames; i++) {
            this.frames.add(() -> {
            });
        }
    }

    private void sendRanking() {
        Bukkit.broadcast(Component.empty());
        Bukkit.broadcast(Messages.info(Prefix.FORCE_ITEM_BATTLE, "Endergebnis"));
        for (int i = 0; i < this.ranking.size(); i++) {
            FibTeam team = this.ranking.get(i);
            int count = team.getFoundCount();
            Bukkit.broadcast(Messages.join(NamedTextColor.GRAY, Prefix.BULLET, "#" + (i + 1) + " ", team.getDisplayName(),
                    Prefix.SEPARATOR, Messages.hl(count + (count == 1 ? " Item" : " Items"))));
        }
        Bukkit.broadcast(Component.empty());
    }

    @Override
    protected void tick() {
        if (this.frame < this.frames.size()) {
            // the last frame starts the next timer, so the index is advanced first
            this.frames.get(this.frame++).run();
        }
    }
}
