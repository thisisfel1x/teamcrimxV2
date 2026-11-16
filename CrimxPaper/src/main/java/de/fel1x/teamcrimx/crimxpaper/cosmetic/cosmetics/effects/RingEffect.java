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

public class RingEffect extends EffectCosmetic {

    private int tick;

    public RingEffect(Player player, CrimxPaper plugin) {
        super(player, plugin);
    }

    @Override
    public Component getDisplayName() {
        return Messages.item("Ringe", NamedTextColor.YELLOW);
    }

    @Override
    public Component[] getDescription() {
        return new Component[]{
                Messages.item("Ringe machen", NamedTextColor.GRAY),
                Messages.item("auch ohne Pfeife", NamedTextColor.GRAY)
        };
    }

    @Override
    public Material getDisplayMaterial() {
        return Material.TOTEM_OF_UNDYING;
    }

    @Override
    public void run() {
        this.tick++;
        Location base = this.player.getLocation();
        // two rings moving up and down the body
        double height = 1 + Math.sin(this.tick * 0.12);
        for (int i = 0; i < 12; i++) {
            double angle = 2 * Math.PI * i / 12 + this.tick * 0.1;
            double x = Math.cos(angle) * 0.8;
            double z = Math.sin(angle) * 0.8;
            this.spawn(Particle.TOTEM_OF_UNDYING, base.clone().add(x, height, z), null);
            this.spawn(Particle.TOTEM_OF_UNDYING, base.clone().add(x, 2 - height, z), null);
        }
    }
}
