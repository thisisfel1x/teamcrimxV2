package de.fel1x.teamcrimx.mlgwars.kit.rework.kits;

import java.util.Arrays;
import java.util.List;
import de.fel1x.teamcrimx.crimxpaper.utils.Titles;
import de.fel1x.teamcrimx.crimxpaper.utils.ProgressBar;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.mlgwars.utils.MlgActionbar;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.Component;
import de.fel1x.teamcrimx.mlgwars.MlgWarsMatch;
import de.fel1x.teamcrimx.mlgwars.kit.rework.Kit;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class TankKit extends Kit {

    public TankKit(Player player, MlgWarsMatch match) {
        super(player, match);
    }

    @Override
    public void initializeKit() {
        super.initializeKit();

        this.player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, Integer.MAX_VALUE, 0, false, false));
        this.player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, Integer.MAX_VALUE, 2, false, false));

        this.player.getAttribute(Attribute.KNOCKBACK_RESISTANCE)
                .setBaseValue(this.player.getAttribute(Attribute.KNOCKBACK_RESISTANCE).getDefaultValue() - 5D);
    }

    @Override
    protected void onInteract(PlayerInteractEvent event) {

    }

    @Override
    public void run() {

    }
}
