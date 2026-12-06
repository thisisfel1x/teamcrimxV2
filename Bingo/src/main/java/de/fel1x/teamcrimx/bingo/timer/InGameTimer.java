package de.fel1x.teamcrimx.bingo.timer;

import de.fel1x.teamcrimx.crimxpaper.game.match.MatchTimer;
import de.fel1x.teamcrimx.bingo.BingoMatch;
import de.fel1x.teamcrimx.bingo.game.Gamestate;
import de.fel1x.teamcrimx.bingo.scenario.Scenario;
import de.fel1x.teamcrimx.bingo.settings.Setting;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The round. Shows the elapsed time, checks inventories and triggers random events.
 */
public class InGameTimer extends MatchTimer<BingoMatch, Gamestate> {

    private final List<Scenario> scenarios;
    private final BossBar bossBar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.GREEN, BossBar.Overlay.NOTCHED_20);
    private final int minDelay;
    private final int maxDelay;
    private int seconds;
    private int nextEvent;
    private int eventDelay;

    public InGameTimer(BingoMatch match) {
        super(match, Gamestate.INGAME);
        this.scenarios = match.getSettings().isEnabled(Setting.EVENTS)
                ? new ArrayList<>(match.getSettings().getEnabledScenarios()) : List.of();
        this.minDelay = Math.max(10, match.getPlugin().getConfig().getInt("events.min-delay", 60));
        this.maxDelay = Math.max(this.minDelay + 1, match.getPlugin().getConfig().getInt("events.max-delay", 180));
    }

    @Override
    protected void onStart() {
        this.match.getGame().setStartTime(System.currentTimeMillis());
        if (!this.scenarios.isEmpty()) {
            this.scheduleNextEvent();
            this.match.audience().showBossBar(this.bossBar);
        }
    }

    @Override
    protected void onStop() {
        this.match.audience().hideBossBar(this.bossBar);
    }

    /** Spectators who join late see the event bar as well */
    public void addViewer(Player player) {
        if (!this.scenarios.isEmpty()) {
            player.showBossBar(this.bossBar);
        }
    }

    /** Players who leave the match lose the event bar */
    public void removeViewer(Player player) {
        player.hideBossBar(this.bossBar);
    }

    @Override
    protected void tick() {
        this.seconds++;
        Component time = Messages.join(NamedTextColor.WHITE, "Vergangene Zeit", Component.text(" ● ", NamedTextColor.DARK_GRAY),
                Messages.hl(format(this.seconds)));
        this.match.audience().sendActionBar(time);

        this.match.getItemTracker().checkAll();
        this.match.getScoreboardHandler().updateTime(this.seconds);

        if (!this.scenarios.isEmpty()) {
            this.tickEvents();
        }
    }

    private void tickEvents() {
        this.nextEvent--;
        if (this.nextEvent <= 0) {
            Scenario scenario = this.scenarios.get(ThreadLocalRandom.current().nextInt(this.scenarios.size()));
            scenario.execute(this.match);
            this.match.broadcast(Messages.info(Prefix.BINGO, "Event", Component.text(" ● ", NamedTextColor.DARK_GRAY),
                    Messages.hl(scenario.getDisplayName())));
            this.scheduleNextEvent();
        }

        float progress = Math.clamp((float) this.nextEvent / this.eventDelay, 0f, 1f);
        this.bossBar.progress(progress);
        this.bossBar.color(progress > 0.66f ? BossBar.Color.GREEN : progress > 0.33f ? BossBar.Color.YELLOW : BossBar.Color.RED);
        this.bossBar.name(Messages.join(NamedTextColor.GRAY, "Nächstes Event in ", Messages.hl(format(this.nextEvent))));
    }

    private void scheduleNextEvent() {
        this.eventDelay = ThreadLocalRandom.current().nextInt(this.minDelay, this.maxDelay + 1);
        this.nextEvent = this.eventDelay;
    }

    public int getSeconds() {
        return this.seconds;
    }

    public static String format(int seconds) {
        int hours = seconds / 3600;
        return hours > 0 ? String.format("%d:%02d:%02d", hours, seconds / 60 % 60, seconds % 60)
                : String.format("%02d:%02d", seconds / 60, seconds % 60);
    }
}
