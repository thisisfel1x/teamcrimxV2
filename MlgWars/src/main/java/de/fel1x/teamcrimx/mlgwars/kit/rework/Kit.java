package de.fel1x.teamcrimx.mlgwars.kit.rework;

import de.fel1x.teamcrimx.crimxapi.text.Messages;
import de.fel1x.teamcrimx.crimxapi.text.Prefix;
import de.fel1x.teamcrimx.mlgwars.MlgWars;
import de.fel1x.teamcrimx.mlgwars.objects.GamePlayer;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Random;
import java.util.UUID;

/**
 * A kit of exactly one player for one round. Created when the round starts
 * ({@link KitRegistry#create}), registered as listener and removed again by {@link #disableKit()}.
 */
public abstract class Kit extends BukkitRunnable implements Listener {

    private static final TextColor COOLDOWN_COLOR = TextColor.color(0xE5680B);

    private final NamespacedKey kitNamespaceKey;
    private long cooldownUntil;
    private boolean disabled;

    public Player player;
    public MlgWars mlgWars;
    public GamePlayer gamePlayer;
    public Random random = new Random();

    public Kit(Player player, MlgWars mlgWars) {
        this.player = player;
        this.mlgWars = mlgWars;
        this.gamePlayer = mlgWars.getData().getGamePlayers().get(player.getUniqueId());
        this.kitNamespaceKey = new NamespacedKey(mlgWars, "KIT");
    }

    /**
     * @return the item which triggers {@link #onInteract}, {@code null} if every item does
     */
    public @Nullable ItemStack getInteractionItemStack() {
        return null;
    }

    public void initializeKit() {
        this.mlgWars.getServer().getPluginManager().registerEvents(this, this.mlgWars);
        this.gamePlayer.setActiveKit(this);
    }

    public void disableKit() {
        if (this.disabled) {
            return;
        }
        this.disabled = true;
        HandlerList.unregisterAll(this);
        try {
            this.cancel();
        } catch (IllegalStateException ignored) {
            // the kit never scheduled itself
        }
    }

    protected abstract void onInteract(PlayerInteractEvent event);

    public boolean shouldConsiderCooldown() {
        return false;
    }

    public void setCooldown(long timeInMillis) {
        this.cooldownUntil = System.currentTimeMillis() + timeInMillis;
    }

    public boolean compareUniqueIDs(UUID toCompare) {
        return toCompare.equals(this.player.getUniqueId());
    }

    /**
     * Removes {@code amount} items from the stack in the main hand.
     */
    public void removeItemByAmount(int amount) {
        ItemStack heldItem = this.player.getInventory().getItemInMainHand();
        if (heldItem.getType().isAir()) {
            return;
        }
        if (heldItem.getAmount() <= amount) {
            this.player.getInventory().setItemInMainHand(null);
        } else {
            heldItem.setAmount(heldItem.getAmount() - amount);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void handleKitInteract(PlayerInteractEvent event) {
        if (!event.getPlayer().equals(this.player) || !event.hasItem()) {
            return;
        }
        if (this.getInteractionItemStack() != null && !this.compareItemStack(event.getItem())) {
            return;
        }

        long remaining = this.cooldownUntil - System.currentTimeMillis();
        if (this.shouldConsiderCooldown() && remaining > 0) {
            this.player.sendMessage(Messages.info(Prefix.MLGWARS, Messages.text(
                    String.format("Bitte warte einen Moment (Item-Cooldown: %.1fs)", remaining / 1000.0), COOLDOWN_COLOR)));
            return;
        }
        this.onInteract(event);
    }

    public boolean compareItemStack(@Nullable ItemStack itemStack) {
        ItemStack interactionItem = this.getInteractionItemStack();
        return interactionItem != null && itemStack != null && itemStack.hasItemMeta()
                && itemStack.getType() == interactionItem.getType()
                && itemStack.getItemMeta().getPersistentDataContainer().has(this.kitNamespaceKey, PersistentDataType.STRING);
    }

    public boolean checkPersistentDataContainer(@NotNull ItemStack itemStack, @NotNull Class<? extends Kit> clazz) {
        return itemStack.hasItemMeta() && itemStack.getItemMeta().getPersistentDataContainer()
                .has(new NamespacedKey(this.mlgWars, clazz.getName()), PersistentDataType.INTEGER);
    }
}
