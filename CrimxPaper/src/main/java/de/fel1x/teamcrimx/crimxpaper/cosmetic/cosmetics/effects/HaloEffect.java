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

public class HaloEffect extends EffectCosmetic {

    private int tick;

    public HaloEffect(Player player, CrimxPaper plugin) {
        super(player, plugin);
    }

    @Override
    public Component getDisplayName() {
        return Messages.item("Halo", NamedTextColor.YELLOW);
    }

    @Override
    public Component[] getDescription() {
        return new Component[]{
                Messages.item("Der Unschuldige :)", NamedTextColor.GRAY)
        };
    }

    @Override
    public Material getDisplayMaterial() {
        return Material.YELLOW_DYE;
    }

    @Override
    public void run() {
        this.tick++;
        Location base = this.player.getLocation();
        // a yellow ring above the head
        Particle.DustOptions dust = new Particle.DustOptions(Color.YELLOW, 0.8f);
        for (int i = 0; i < 16; i++) {
            double angle = 2 * Math.PI * i / 16;
            this.spawn(Particle.DUST, base.clone().add(Math.cos(angle) * 0.35, 2.15, Math.sin(angle) * 0.35), dust);
        }
    }
}
