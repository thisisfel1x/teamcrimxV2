package de.fel1x.teamcrimx.crimxpaper.cosmetic.cosmetics.effects;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxpaper.CrimxPaper;
import de.fel1x.teamcrimx.crimxpaper.cosmetic.EffectCosmetic;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

public class CelebrationEffect extends EffectCosmetic {

    private int tick;

    public CelebrationEffect(Player player, CrimxPaper plugin) {
        super(player, plugin);
    }

    @Override
    public Component getDisplayName() {
        return Messages.item("Feuerwerk", NamedTextColor.YELLOW);
    }

    @Override
    public Component[] getDescription() {
        return new Component[]{
                Messages.item("Frohes Neues", NamedTextColor.GRAY)
        };
    }

    @Override
    public Material getDisplayMaterial() {
        return Material.FIREWORK_STAR;
    }

    @Override
    public void run() {
        this.tick++;
        Location base = this.player.getLocation();
        // every second a small colorful burst next to the player
        if (this.tick % 10 != 0) {
            return;
        }
        Location center = base.clone().add(this.random.nextDouble(-1.5, 1.5), 2 + this.random.nextDouble(1.5),
                this.random.nextDouble(-1.5, 1.5));
        Particle.DustOptions dust = new Particle.DustOptions(this.rainbow(this.random.nextInt(360)), 1f);
        for (int i = 0; i < 20; i++) {
            this.spawn(Particle.DUST, center.clone().add(this.random.nextGaussian() * 0.35,
                    this.random.nextGaussian() * 0.35, this.random.nextGaussian() * 0.35), dust);
        }
    }
}
