package de.fel1x.teamcrimx.crimxpaper.game.combat;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * Combat like in Minecraft 1.8: no attack cooldown and no sweep attacks. Register it as listener
 * on servers which use it; it applies itself to every joining player.
 */
public final class LegacyCombat implements Listener {

    /** high enough that the attack cooldown is always full */
    private static final double LEGACY_ATTACK_SPEED = 1024;
    private static final double DEFAULT_ATTACK_SPEED = 4;

    public static void apply(Player player) {
        setAttackSpeed(player, LEGACY_ATTACK_SPEED);
    }

    public static void reset(Player player) {
        setAttackSpeed(player, DEFAULT_ATTACK_SPEED);
    }

    private static void setAttackSpeed(Player player, double value) {
        AttributeInstance attribute = player.getAttribute(Attribute.ATTACK_SPEED);
        if (attribute != null) {
            attribute.setBaseValue(value);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void on(PlayerJoinEvent event) {
        apply(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void on(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) {
            event.setCancelled(true);
        }
    }
}
