package de.fel1x.teamcrimx.mlgwars.kit.rework.kits;

import java.util.Arrays;
import java.util.List;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.mlgwars.utils.MlgActionbar;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.Component;
import de.fel1x.teamcrimx.crimxpaper.utils.ProgressBar;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.kit.rework.Kit;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;

public class KangarooKit extends Kit {

    private boolean hasDelay;
    private int timer;
    private int taskId = -1;

    public KangarooKit(Player player, MlgWars mlgWars) {
        super(player, mlgWars);
    }

    @Override
    public void initializeKit() {
        super.initializeKit();
        this.hasDelay = false;
        Bukkit.getScheduler().runTaskLater(this.mlgWars, () -> this.player.setAllowFlight(true), 20L);
    }

    @Override
    public void disableKit() {
        super.disableKit();
        Bukkit.getScheduler().cancelTask(this.taskId);
    }

    @Override
    protected void onInteract(PlayerInteractEvent event) {

    }

    @EventHandler
    public void on(PlayerToggleFlightEvent event) {
        if(!this.compareUniqueIDs(event.getPlayer().getUniqueId())) {
            return;
        }

        if(this.hasDelay) {
            return;
        }

        event.setCancelled(true);
        this.player.setFlying(false);
        this.player.setAllowFlight(false);

        this.player.setVelocity(this.player.getLocation().getDirection().multiply(2.0D).setY(0.9D));
        this.player.playSound(this.player.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 5, 3);

        this.timer = 5;
        this.hasDelay = true;

        this.gamePlayer.setActionbarOverridden(true);
        this.runKangarooTask();
        this.taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(this.mlgWars, this::runKangarooTask, 0L, 20L);
    }

    public void runKangarooTask() {
        this.gamePlayer.getMlgActionbar().sendActionbar(this.player, MlgActionbar.status("Känguru", NamedTextColor.GREEN,
                ProgressBar.of(this.timer, 5, 5, '█', NamedTextColor.GREEN, NamedTextColor.DARK_GRAY)));

        if(this.timer <= 0) {
            this.gamePlayer.getMlgActionbar().sendActionbar(this.player, MlgActionbar.status("Känguru", NamedTextColor.GREEN,
                    Component.text("Bereit", NamedTextColor.GREEN)));
            Bukkit.getScheduler().cancelTask(this.taskId);
            this.hasDelay = false;
            this.player.setAllowFlight(true);
            this.gamePlayer.setActionbarOverridden(false);
        }

        this.timer--;
    }

    @Override
    public void run() {
    }
}
