package de.fel1x.teamcrimx.bedwars.special;

import de.fel1x.teamcrimx.bedwars.BedWars;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Invisible players are really invisible: other players do not see their armor and items.
 * The server sends the real equipment again after every change, so it is hidden repeatedly while
 * the effect lasts.
 */
public class InvisibilityListener implements Listener {

    private static final long REFRESH_TICKS = 4;
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HEAD,
            EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Map<EquipmentSlot, ItemStack> EMPTY = new EnumMap<>(EquipmentSlot.class);

    static {
        for (EquipmentSlot slot : SLOTS) {
            EMPTY.put(slot, new ItemStack(Material.AIR));
        }
    }

    private final BedWars bedWars;
    private final Map<UUID, BukkitTask> hidden = new HashMap<>();

    public InvisibilityListener(BedWars bedWars) {
        this.bedWars = bedWars;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void on(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Player player) || event.getModifiedType() != PotionEffectType.INVISIBILITY) {
            return;
        }
        if (event.getNewEffect() != null) {
            this.hide(player);
        } else {
            this.show(player);
        }
    }

    @EventHandler
    public void on(PlayerQuitEvent event) {
        BukkitTask task = this.hidden.remove(event.getPlayer().getUniqueId());
        if (task != null) {
            task.cancel();
        }
    }

    private void hide(Player player) {
        if (this.hidden.containsKey(player.getUniqueId())) {
            return;
        }
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(this.bedWars, () -> {
            if (!player.isOnline() || !player.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
                this.show(player);
                return;
            }
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (viewer != player && viewer.canSee(player)) {
                    viewer.sendEquipmentChange(player, EMPTY);
                }
            }
        }, 1L, REFRESH_TICKS);
        this.hidden.put(player.getUniqueId(), task);
    }

    private void show(Player player) {
        BukkitTask task = this.hidden.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
        }
        if (!player.isOnline()) {
            return;
        }
        Map<EquipmentSlot, ItemStack> equipment = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : SLOTS) {
            equipment.put(slot, player.getInventory().getItem(slot));
        }
        // players of other matches cannot see the player at all
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer != player && viewer.canSee(player)) {
                viewer.sendEquipmentChange(player, equipment);
            }
        }
    }
}
