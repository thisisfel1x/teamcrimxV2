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

public class CompanionEffect extends EffectCosmetic {

    private int tick;

    public CompanionEffect(Player player, CrimxPaper plugin) {
        super(player, plugin);
    }

    @Override
    public Component getDisplayName() {
        return Messages.item("Kompanion", NamedTextColor.YELLOW);
    }

    @Override
    public Component[] getDescription() {
        return new Component[]{
                Messages.item("Ein treuer Begleiter", NamedTextColor.GRAY),
                Messages.item("mit viel RGB für FPS", NamedTextColor.GRAY)
        };
    }

    @Override
    public Material getDisplayMaterial() {
        return Material.BLUE_DYE;
    }

    @Override
    public void run() {
        this.tick++;
        Location base = this.player.getLocation();
        // a small rainbow orb which circles around the player
        double angle = this.tick * 0.15;
        Location orb = base.clone().add(Math.cos(angle) * 1.1, 1.2 + Math.sin(angle * 2) * 0.25, Math.sin(angle) * 1.1);
        this.spawn(Particle.DUST, orb, new Particle.DustOptions(this.rainbow(this.tick * 4), 1.2f));
    }
}
