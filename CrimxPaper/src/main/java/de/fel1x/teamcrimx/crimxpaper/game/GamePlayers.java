package de.fel1x.teamcrimx.crimxpaper.game;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;

/**
 * Player helpers every game needs: join and quit messages, resetting a player.
 */
public final class GamePlayers {

    private GamePlayers() {
    }

    /** {@code » Name hat das Spiel betreten} */
    public static Component joinMessage(Player player) {
        return Component.text().append(Component.text("» ", NamedTextColor.DARK_GRAY))
                .append(player.displayName()).append(Component.text(" hat das Spiel betreten", NamedTextColor.GRAY)).build();
    }

    /** {@code « Name hat das Spiel verlassen} */
    public static Component quitMessage(Player player) {
        return Component.text().append(Component.text("« ", NamedTextColor.DARK_GRAY))
                .append(player.displayName()).append(Component.text(" hat das Spiel verlassen", NamedTextColor.GRAY)).build();
    }

    /**
     * Clears inventory and effects and restores health, hunger and experience.
     * <p>
     * A dead player (e.g. the final kill ends the round inside the death event) is not healed:
     * the server would treat them as alive while the client still shows the death screen, and the
     * respawn button would do nothing. The respawn restores the health anyway.
     */
    public static void reset(Player player) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        if (!player.isDead()) {
            var maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
            player.setHealth(maxHealth != null ? maxHealth.getValue() : 20);
        }
        player.setFoodLevel(20);
        player.setSaturation(5);
        player.setLevel(0);
        player.setExp(0);
        player.setFireTicks(0);
        player.setFallDistance(0);
        player.setAllowFlight(false);
        player.getActivePotionEffects().forEach(effect -> player.removePotionEffect(effect.getType()));
    }
}
